package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class VariantHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @InjectMock MeasurementReferencePort measurement;
    @Inject PgPool pool;

    @BeforeEach void provider() {
        when(measurement.requireActiveUnit(anyString())).thenAnswer(call -> {
            String code=call.getArgument(0);
            if (code.equals("DOWN")) return Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE"));
            if (!Set.of("EA","KGM","LBR","LTR","HUR").contains(code)) return Uni.createFrom().failure(CatalogException.invalid("UNKNOWN_UNIT"));
            return Uni.createFrom().item(new MeasurementReferencePort.UnitReference(code,"FIXTURE"));
        });
    }

    @Test void standardAndCommercialPresentationsAreDistinctAndExact() {
        var item=item(A,"PRESENTATIONS","PHYSICAL_PRODUCT");
        var route=variants(A,item);
        var standard=create(A,route,body("STD","EA",null,null,"[]"));
        var half=create(A,route,body("HALF","EA","0.5","KGM","[]"));
        create(A,route,body("FIFTY","EA","50","KGM","[]"));
        create(A,route,body("BULK-KG","KGM",null,null,"[]"));
        create(A,route,body("BULK-LB","LBR",null,null,"[]"));
        create(A,route,body("VOLUME","LTR","0.75","LTR","[]"));
        assertEquals(7,UUID.fromString(standard).version());
        request(A).body(body("DUPLICATE","EA","0.500","KGM","[]")).post(route).then().statusCode(409);
        request(A).get(route).then().statusCode(200).body("data.total",equalTo(6));
        request(A).get(route+"/"+half).then().statusCode(200).body("data.status",equalTo("DRAFT")).body("data.combinationKey",nullValue());
        var service=item(A,"SERVICE_VARIANT","SERVICE");create(A,variants(A,service),body("HOURS","HUR",null,null,"[]"));
        var digital=item(A,"DIGITAL_VARIANT","DIGITAL_PRODUCT");create(A,variants(A,digital),body("DIGITAL","EA",null,null,"[]"));
        request(A).body(body("STD","EA","1","KGM","[]")).post(variants(A,digital)).then().statusCode(409);
        var foreign=item(B,"PRESENTATIONS","PHYSICAL_PRODUCT");create(B,variants(B,foreign),body("STD","EA",null,null,"[]"));
        request(A).queryParam("sku"," STD ").get("/v1/companies/"+A+"/variants").then().statusCode(200).body("data.id",equalTo(standard));
        request(B).get(variants(B,foreign)+"/"+standard).then().statusCode(404);
        request(A).get(variants(A,digital)+"/"+standard).then().statusCode(404);
    }

    @Test void axisCreationIsAtomicOrderIndependentAndValidatesOwnership() {
        var item=item(A,"AXES","PHYSICAL_PRODUCT");var route=variants(A,item);
        var color=axis(item,"COLOR_AXIS","SINGLE_SELECT");var size=axis(item,"SIZE_AXIS","TEXT");
        var red=option(color,"RED");var blue=option(color,"BLUE");
        var wrongAttr=attribute(A,"WRONG_AXIS_OPTION","SINGLE_SELECT");var wrong=option(wrongAttr,"WRONG");
        var colorRed=axisJson(color,"SINGLE_SELECT","\""+red+"\"");
        var colorBlue=axisJson(color,"SINGLE_SELECT","\""+blue+"\"");
        var large=axisJson(size,"TEXT","\"large\"");var small=axisJson(size,"TEXT","\"small\"");
        var first=create(A,route,body("RED-L","EA",null,null,"["+colorRed+","+large+"]"));
        request(A).body(body("DUP-AXES","EA",null,null,"["+large+","+colorRed+"]")).post(route).then().statusCode(409);
        create(A,route,body("BLUE-L","EA",null,null,"["+large+","+colorBlue+"]"));
        create(A,route,body("RED-S","EA",null,null,"["+small+","+colorRed+"]"));
        request(A).body(body("MISSING","EA",null,null,"["+large+"]")).post(route).then().statusCode(400);
        request(A).body(body("WRONG","EA",null,null,"["+large+","+axisJson(color,"SINGLE_SELECT","\""+wrong+"\"")+"]"))
                .post(route).then().statusCode(404);
        request(A).body(body("TYPE","EA",null,null,"["+large+","+axisJson(color,"TEXT","\"red\"")+"]"))
                .post(route).then().statusCode(400);
        request(A).get(route).then().statusCode(200).body("data.total",equalTo(3));
        assertEquals(2L,queryCount("select count(*) as count from catalog_variant_attribute_values where variant_id=$1",first));
    }

    @Test void patchRecomputesPresentationHashAndProtectsUsedIdentity() {
        var item=item(A,"PATCH_VARIANT","PHYSICAL_PRODUCT");var route=variants(A,item);
        var first=create(A,route,body("PATCH-1","EA","0.5","KGM","[]"));create(A,route,body("PATCH-2","EA","2","KGM","[]"));
        var originalHash=hash(first);
        request(A).body("{\"contentQuantity\":1}").patch(route+"/"+first).then().statusCode(200);
        assertNotEquals(originalHash,hash(first));
        var newHash=hash(first);
        request(A).body("{\"contentQuantity\":2}").patch(route+"/"+first).then().statusCode(409);
        assertEquals(newHash,hash(first));
        request(A).body("{\"contentQuantity\":1.000000000}").patch(route+"/"+first).then().statusCode(200);
        assertEquals(2L,queryCount("select count(*) as count from outbox_events where aggregate_id=$1",first));
        request(A).body("{\"contentQuantity\":null}").patch(route+"/"+first).then().statusCode(400);
        request(A).body("{\"contentQuantity\":null,\"contentUnitOfMeasureCode\":null}").patch(route+"/"+first).then().statusCode(200);
        setVariantStatus(first,"ACTIVE");
        request(A).body(Map.of("sku","NEW-SKU")).patch(route+"/"+first).then().statusCode(409);
        request(A).body(Map.of("unitOfMeasureCode","KGM")).patch(route+"/"+first).then().statusCode(409);
        request(A).body(Map.of("name","Descriptive")).patch(route+"/"+first).then().statusCode(200);
        setVariantStatus(first,"ARCHIVED");
        request(A).body(Map.of("name","Rejected")).patch(route+"/"+first).then().statusCode(409);
    }

    @Test void invalidUnitsAndQuantityFailBeforeMutationAndReadsRemainAvailable() {
        var item=item(A,"INVALID_VARIANT","PHYSICAL_PRODUCT");var route=variants(A,item);
        request(A).body(body("BAD-UNIT","UNKNOWN",null,null,"[]")).post(route).then().statusCode(400);
        request(A).body(body("DOWN-UNIT","DOWN",null,null,"[]")).post(route).then().statusCode(503);
        request(A).body(body("BAD-QTY","EA","-1","KGM","[]")).post(route).then().statusCode(400);
        request(A).body(body("BAD-PAIR","EA","1",null,"[]")).post(route).then().statusCode(400);
        request(A).body(body("BAD-PRECISION","EA","0.123456789","KGM","[]")).post(route).then().statusCode(400);
        var id=create(A,route,body("VALID-UNIT","EA","1234567890123456.12345678","KGM","[]"));
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        request(A).get(route+"/"+id).then().statusCode(200).body(containsString("1234567890123456.12345678"));
        request(A).body(Map.of("name","Still editable")).patch(route+"/"+id).then().statusCode(200);
        pool.preparedQuery("update catalog_items set status='ARCHIVED' where id=$1").execute(Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5));
        request(A).body(Map.of("name","No")).patch(route+"/"+id).then().statusCode(409);
        request(A).body(body("ARCHIVED-PARENT","EA",null,null,"[]")).post(route).then().statusCode(409);
    }

    @Test void concurrentIdentityConflictAndInheritedBrands() {
        var item=item(A,"VARIANT_RACE","PHYSICAL_PRODUCT");var route=variants(A,item);
        var brand1=brand("VARIANT_BRAND1");var brand2=brand("VARIANT_BRAND2");
        request(A).body(Map.of("brandIds",List.of(brand1,brand2))).put("/v1/companies/"+A+"/catalog-items/"+item+"/brands").then().statusCode(200);
        var first=CompletableFuture.supplyAsync(()->request(A).body(body("RACE1","EA",null,null,"[]")).post(route).statusCode());
        var second=CompletableFuture.supplyAsync(()->request(A).body(body("RACE2","EA",null,null,"[]")).post(route).statusCode());
        assertEquals(Set.of(201,409),Set.of(first.join(),second.join()));
        var id=request(A).get(route).then().statusCode(200).body("data.total",equalTo(1))
                .body("data.items[0].brandIds",containsInAnyOrder(brand1,brand2)).extract().<String>path("data.items[0].id");
        request(A).delete("/v1/companies/"+A+"/catalog-items/"+item+"/brands/"+brand1).then().statusCode(200);
        request(A).get(route+"/"+id).then().statusCode(200).body("data.brandIds",contains(brand2));
    }

    private String body(String sku,String unit,String qty,String contentUnit,String axes) {
        return "{\"sku\":\"%s\",\"unitOfMeasureCode\":\"%s\",\"contentQuantity\":%s,\"contentUnitOfMeasureCode\":%s,\"axisValues\":%s}"
                .formatted(sku,unit,qty==null?"null":qty,contentUnit==null?"null":"\""+contentUnit+"\"",axes);
    }
    private String axisJson(String id,String type,String value) {
        return "{\"attributeId\":\"%s\",\"value\":{\"type\":\"%s\",\"value\":%s}}".formatted(id,type,value);
    }
    private String create(String company,String route,String body) { return request(company).body(body).post(route).then().log().ifValidationFails()
            .statusCode(201).extract().path("data.id"); }
    private String item(String company,String code,String type) { return request(company).body(Map.of("code",code,"name",code,"itemType",type))
            .post("/v1/companies/"+company+"/catalog-items").then().statusCode(201).extract().path("data.id"); }
    private String attribute(String company,String code,String type) { return request(company).body(Map.of("code",code,"name",code,"dataType",type))
            .post("/v1/companies/"+company+"/attribute-definitions").then().statusCode(201).extract().path("data.id"); }
    private String axis(String item,String code,String type) {
        var id=attribute(A,code,type);
        request(A).body(Map.of("scope","VARIANT","isRequired",true,"isVariantAxis",true))
                .put("/v1/companies/"+A+"/catalog-items/"+item+"/attributes/configurations/"+id).then().statusCode(200);return id;
    }
    private String option(String attr,String code) { return request(A).body(Map.of("code",code,"label",code))
            .post("/v1/companies/"+A+"/attribute-definitions/"+attr+"/options").then().statusCode(201).extract().path("data.id"); }
    private String brand(String code) { return request(A).body(Map.of("code",code,"name",code))
            .post("/v1/companies/"+A+"/brands").then().statusCode(201).extract().path("data.id"); }
    private long queryCount(String sql,String id) { return pool.preparedQuery(sql).execute(Tuple.of(UUID.fromString(id)))
            .await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private String hash(String id) { return pool.preparedQuery("select combination_key from catalog_item_variants where id=$1")
            .execute(Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getString("combination_key"); }
    private void setVariantStatus(String id,String status) { pool.preparedQuery("update catalog_item_variants set status=cast($1 as catalog_status) where id=$2")
            .execute(Tuple.of(status,UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)); }
    private RequestSpecification request(String company) { return given().header("Authorized-Company-Ids",company)
            .header("User-Id","variant-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
    private String variants(String company,String item) { return "/v1/companies/"+company+"/catalog-items/"+item+"/variants"; }
}
