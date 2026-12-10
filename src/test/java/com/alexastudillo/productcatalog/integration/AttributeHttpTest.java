package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class AttributeHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @InjectMock MeasurementReferencePort measurement;
    @Inject PgPool pool;

    @BeforeEach void providerContract() {
        when(measurement.requireActiveUnit(anyString())).thenAnswer(call -> {
            String code=call.getArgument(0);
            if (code.equals("DOWN")) return Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE"));
            if (code.equals("BROKEN")) return Uni.createFrom().failure(new CatalogException(CatalogException.Kind.BAD_DEPENDENCY,"INVALID_MEASUREMENT_RESPONSE"));
            if (!Set.of("KG","G").contains(code)) return Uni.createFrom().failure(CatalogException.invalid("UNKNOWN_UNIT"));
            return Uni.createFrom().item(new MeasurementReferencePort.UnitReference(code,"MASS"));
        });
    }

    @Test void allNativeTypesAndCompanyIsolation() {
        for (var type:List.of("TEXT","INTEGER","DECIMAL","BOOLEAN","DATE","SINGLE_SELECT","MULTI_SELECT")) {
            var id=attribute(A,type,type,null);
            request(A).get(attributes(A)+"/"+id).then().statusCode(200)
                    .body("data.dataType",equalTo(type)).body("data.createdBy",equalTo("attribute-operator"));
            request(B).get(attributes(B)+"/"+id).then().statusCode(404);
        }
        attribute(B,"TEXT","TEXT",null);
        request(A).body(Map.of("code"," TEXT ","name","Duplicate","dataType","TEXT")).post(attributes(A)).then().statusCode(409);
        request(A).queryParam("dataType","DECIMAL").queryParam("code","DECIMAL").get(attributes(A)).then().statusCode(200)
                .body("data.total",equalTo(1));
        request(A).body(Map.of("code","LONG".repeat(17),"name","Invalid","dataType","TEXT")).post(attributes(A)).then().statusCode(400);
    }

    @Test void unitsAreValidatedAndProviderOutagesFailClosed() {
        var id=attribute(A,"NUMERIC","INTEGER","KG");
        request(A).get(attributes(A)+"/"+id).then().statusCode(200).body("data.unitOfMeasureCode",equalTo("KG"));
        request(A).body(Map.of("code","BAD","name","Bad","dataType","TEXT","unitOfMeasureCode","KG")).post(attributes(A)).then().statusCode(400);
        for (var entry:Map.of("UNKNOWN",400,"DOWN",503,"BROKEN",502).entrySet()) {
            request(A).body(Map.of("code",entry.getKey(),"name","Bad","dataType","DECIMAL","unitOfMeasureCode",entry.getKey()))
                    .post(attributes(A)).then().statusCode(entry.getValue());
        }
        request(A).body(Map.of("unitOfMeasureCode","G","dataType","DECIMAL")).patch(attributes(A)+"/"+id).then().statusCode(200)
                .body("data.dataType",equalTo("DECIMAL")).body("data.unitOfMeasureCode",equalTo("G"));
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        request(A).body(Map.of("name","Descriptive")).patch(attributes(A)+"/"+id).then().statusCode(200);
        request(A).get(attributes(A)+"/"+id).then().statusCode(200);
    }

    @Test void configuredDefinitionsCannotChangeTypeOrUnits() {
        var attr=attribute(A,"REFERENCED","INTEGER","KG");
        var item=request(A).body(Map.of("code","ATTR_ITEM","name","Item","itemType","SERVICE"))
                .post("/v1/companies/"+A+"/catalog-items").then().statusCode(201).extract().<String>path("data.id");
        pool.preparedQuery("""
            insert into catalog_item_attributes(company_id,catalog_item_id,attribute_id,scope,created_at,created_by,updated_at,updated_by)
            values ($1,$2,$3,'ITEM',now(),'fixture',now(),'fixture')
            """).execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(A),UUID.fromString(item),UUID.fromString(attr)))
                .await().atMost(Duration.ofSeconds(5));
        request(A).body(Map.of("dataType","DECIMAL")).patch(attributes(A)+"/"+attr).then().statusCode(409).body("code",equalTo("ATTRIBUTE_TYPE_IMMUTABLE"));
        request(A).body(Map.of("unitOfMeasureCode","G")).patch(attributes(A)+"/"+attr).then().statusCode(409).body("code",equalTo("ATTRIBUTE_UNIT_IMMUTABLE"));
        request(A).body(Map.of("description","Allowed")).patch(attributes(A)+"/"+attr).then().statusCode(200);
    }

    @Test void optionsAreScopedOrderedAndPreventTypeMigration() {
        var attr=attribute(A,"COLOR","SINGLE_SELECT",null);
        var route=attributes(A)+"/"+attr+"/options";
        var blue=option(route,"BLUE","Blue",2);var red=option(route,"RED"," Red ",1);
        request(A).get(route).then().statusCode(200).body("data.items.id",contains(red,blue));
        request(A).body(Map.of("code","R2","label","RED")).post(route).then().statusCode(409);
        request(A).body(Map.of("code","RED","label","Other")).post(route).then().statusCode(409);
        request(A).body(Map.of("code","L","label","X".repeat(151))).post(route).then().statusCode(400);
        request(A).body(Map.of("dataType","MULTI_SELECT")).patch(attributes(A)+"/"+attr).then().statusCode(409);
        var text=attribute(A,"NON_SELECT","TEXT",null);
        request(A).body(Map.of("code","X","label","X")).post(attributes(A)+"/"+text+"/options").then().statusCode(409);
        var foreign=attribute(B,"COLOR","MULTI_SELECT",null);
        request(A).get(attributes(A)+"/"+foreign+"/options").then().statusCode(404);
        request(A).get(attributes(A)+"/"+text+"/options/"+red).then().statusCode(404);
        request(A).post(route+"/"+red+"/deactivate").then().statusCode(200).body("data.isActive",equalTo(false));
        var before=request(A).get(route+"/"+red).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request(A).post(route+"/"+red+"/deactivate").then().statusCode(200).body("data.updatedAt",equalTo(before));
        assertEquals(2,eventCount(red));
        request(A).post(attributes(A)+"/"+attr+"/deactivate").then().statusCode(200);
        request(A).get(route+"/"+red).then().statusCode(200).body("data.isActive",equalTo(false));
        request(A).body(Map.of("code","G","label","Green")).post(route).then().statusCode(409);
    }
    private String attribute(String company,String code,String type,String unit) {
        var body=new HashMap<String,Object>();body.put("code",code);body.put("name",code);body.put("dataType",type);
        if(unit!=null) body.put("unitOfMeasureCode",unit);
        return request(company).body(body).post(attributes(company)).then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private String option(String route,String code,String label,int order) {
        return request(A).body(Map.of("code",code,"label",label,"sortOrder",order)).post(route).then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private long eventCount(String id) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count");
    }
    private RequestSpecification request(String company) { return given().header("Authorized-Company-Ids",company)
            .header("User-Id","attribute-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
    private String attributes(String company) { return "/v1/companies/"+company+"/attribute-definitions"; }
}
