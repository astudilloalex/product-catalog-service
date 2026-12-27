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
            if (!Set.of("KG","GRM").contains(code)) return Uni.createFrom().failure(CatalogException.invalid("UNKNOWN_UNIT"));
            return Uni.createFrom().item(new MeasurementReferencePort.UnitReference(code,"MASS"));
        });
    }

    @Test void allNativeTypesAndCompanyIsolation() {
        for (var type:List.of("TEXT","INTEGER","DECIMAL","BOOLEAN","DATE","SINGLE_SELECT","MULTI_SELECT")) {
            var id=attribute(A,type,type,null);
            request(A).get("/api/v1/attribute-definitions/get/"+id).then().statusCode(200)
                    .body("data.dataType",equalTo(type)).body("data.createdBy",equalTo("attribute-operator"));
            request(B).get("/api/v1/attribute-definitions/get/"+id).then().statusCode(404);
        }
        attribute(B,"TEXT","TEXT",null);
        request(A).body(Map.of("code"," TEXT ","name","Duplicate","dataType","TEXT")).post("/api/v1/attribute-definitions/create").then().statusCode(409);
        request(A).queryParam("dataType","DECIMAL").queryParam("code","DECIMAL").get("/api/v1/attribute-definitions/list").then().statusCode(200)
                .body("data.total",equalTo(1));
        request(A).body(Map.of("code","LONG".repeat(17),"name","Invalid","dataType","TEXT")).post("/api/v1/attribute-definitions/create").then().statusCode(400);
    }

    @Test void unitsAreValidatedAndProviderOutagesFailClosed() {
        var id=attribute(A,"NUMERIC","INTEGER","KG");
        request(A).get("/api/v1/attribute-definitions/get/"+id).then().statusCode(200).body("data.unitOfMeasureCode",equalTo("KG"));
        request(A).body(Map.of("code","BAD","name","Bad","dataType","TEXT","unitOfMeasureCode","KG")).post("/api/v1/attribute-definitions/create").then().statusCode(400);
        for (var entry:Map.of("UNKNOWN",400,"DOWN",503,"BROKEN",502).entrySet()) {
            request(A).body(Map.of("code",entry.getKey(),"name","Bad","dataType","DECIMAL","unitOfMeasureCode",entry.getKey()))
                    .post("/api/v1/attribute-definitions/create").then().statusCode(entry.getValue());
        }
        request(A).body(Map.of("unitOfMeasureCode","GRM","dataType","DECIMAL")).patch("/api/v1/attribute-definitions/update/"+id).then().statusCode(200)
                .body("data.dataType",equalTo("DECIMAL")).body("data.unitOfMeasureCode",equalTo("GRM"));
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        request(A).body(Map.of("name","Descriptive")).patch("/api/v1/attribute-definitions/update/"+id).then().statusCode(200);
        request(A).get("/api/v1/attribute-definitions/get/"+id).then().statusCode(200);
    }

    @Test void configuredDefinitionsCannotChangeTypeOrUnits() {
        var attr=attribute(A,"REFERENCED","INTEGER","KG");
        var item=request(A).body(Map.of("code","ATTR_ITEM","name","Item","itemType","SERVICE"))
                .post("/api/v1/catalog-items/create").then().statusCode(201).extract().<String>path("data.id");
        pool.preparedQuery("""
            insert into catalog_item_attributes(company_id,catalog_item_id,attribute_id,scope,created_at,created_by,updated_at,updated_by)
            values ($1,$2,$3,'ITEM',now(),'fixture',now(),'fixture')
            """).execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(A),UUID.fromString(item),UUID.fromString(attr)))
                .await().atMost(Duration.ofSeconds(5));
        request(A).body(Map.of("dataType","DECIMAL")).patch("/api/v1/attribute-definitions/update/"+attr).then().statusCode(409).body("code",equalTo("ATTRIBUTE_TYPE_IMMUTABLE"));
        request(A).body(Map.of("unitOfMeasureCode","GRM")).patch("/api/v1/attribute-definitions/update/"+attr).then().statusCode(409).body("code",equalTo("ATTRIBUTE_UNIT_IMMUTABLE"));
        request(A).body(Map.of("description","Allowed")).patch("/api/v1/attribute-definitions/update/"+attr).then().statusCode(200);
    }

    @Test void optionsAreScopedOrderedAndPreventTypeMigration() {
        var attr=attribute(A,"COLOR","SINGLE_SELECT",null);

        var blue=option(attr,"BLUE","Blue",2);var red=option(attr,"RED"," Red ",1);
        request(A).get("/api/v1/attribute-options/list?attributeId="+attr).then().statusCode(200).body("data.items.id",contains(red,blue));
        request(A).body(Map.of("attributeId",attr,"code","R2","label","RED")).post("/api/v1/attribute-options/create").then().statusCode(409);
        request(A).body(Map.of("attributeId",attr,"code","RED","label","Other")).post("/api/v1/attribute-options/create").then().statusCode(409);
        request(A).body(Map.of("attributeId",attr,"code","L","label","X".repeat(151))).post("/api/v1/attribute-options/create").then().statusCode(400);
        request(A).body(Map.of("dataType","MULTI_SELECT")).patch("/api/v1/attribute-definitions/update/"+attr).then().statusCode(409);
        var text=attribute(A,"NON_SELECT","TEXT",null);
        request(A).body(Map.of("attributeId",text,"code","X","label","X")).post("/api/v1/attribute-options/create").then().statusCode(409);
        var foreign=attribute(B,"COLOR","MULTI_SELECT",null);
        request(A).get("/api/v1/attribute-options/list?attributeId="+foreign).then().statusCode(404);
        request(A).get("/api/v1/attribute-options/get/"+text+"/"+red).then().statusCode(404);
        request(A).post("/api/v1/attribute-options/deactivate/"+attr+"/"+red).then().statusCode(200).body("data.isActive",equalTo(false));
        var before=request(A).get("/api/v1/attribute-options/get/"+attr+"/"+red).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request(A).post("/api/v1/attribute-options/deactivate/"+attr+"/"+red).then().statusCode(200).body("data.updatedAt",equalTo(before));
        assertEquals(2,eventCount(red));
        request(A).post("/api/v1/attribute-definitions/deactivate/"+attr).then().statusCode(200);
        request(A).get("/api/v1/attribute-options/get/"+attr+"/"+red).then().statusCode(200).body("data.isActive",equalTo(false));
        request(A).body(Map.of("attributeId",attr,"code","G","label","Green")).post("/api/v1/attribute-options/create").then().statusCode(409);
    }
    private String attribute(String company,String code,String type,String unit) {
        var body=new HashMap<String,Object>();body.put("code",code);body.put("name",code);body.put("dataType",type);
        if(unit!=null) body.put("unitOfMeasureCode",unit);
        return request(company).body(body).post("/api/v1/attribute-definitions/create").then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private String option(String attr,String code,String label,int order) {
        return request(A).body(Map.of("attributeId",attr,"code",code,"label",label,"sortOrder",order)).post("/api/v1/attribute-options/create").then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private long eventCount(String id) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count");
    }
    private RequestSpecification request(String company) { return given().header("Company-Id",company).header("Authorized-Company-Ids",company)
            .header("User-Id","attribute-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
