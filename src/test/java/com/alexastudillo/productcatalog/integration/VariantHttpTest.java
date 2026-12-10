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

        var standard=create(A,body(item,"STD","EA",null,null,"[]"));
        var half=create(A,body(item,"HALF","EA","0.5","KGM","[]"));
        create(A,body(item,"FIFTY","EA","50","KGM","[]"));
        create(A,body(item,"BULK-KG","KGM",null,null,"[]"));
        create(A,body(item,"BULK-LB","LBR",null,null,"[]"));
        create(A,body(item,"VOLUME","LTR","0.75","LTR","[]"));
        assertEquals(7,UUID.fromString(standard).version());
        request(A).body(body(item,"DUPLICATE","EA","0.500","KGM","[]")).post("/api/v1/variants/create").then().statusCode(409);
        request(A).get("/api/v1/variants/list?itemId="+item).then().statusCode(200).body("data.total",equalTo(6));
        request(A).get("/api/v1/variants/get/"+item+"/"+half).then().statusCode(200).body("data.status",equalTo("DRAFT")).body("data.combinationKey",nullValue());
        var service=item(A,"SERVICE_VARIANT","SERVICE");create(A,body(service,"HOURS","HUR",null,null,"[]"));
        var digital=item(A,"DIGITAL_VARIANT","DIGITAL_PRODUCT");create(A,body(digital,"DIGITAL","EA",null,null,"[]"));
        request(A).body(body(digital,"STD","EA","1","KGM","[]")).post("/api/v1/variants/create").then().statusCode(409);
        var foreign=item(B,"PRESENTATIONS","PHYSICAL_PRODUCT");create(B,body(foreign,"STD","EA",null,null,"[]"));
        request(A).queryParam("sku"," STD ").get("/api/v1/variants/lookup").then().statusCode(200).body("data.id",equalTo(standard));
        request(B).get("/api/v1/variants/get/"+foreign+"/"+standard).then().statusCode(404);
        request(A).get("/api/v1/variants/get/"+digital+"/"+standard).then().statusCode(404);
    }

    @Test void axisCreationIsAtomicOrderIndependentAndValidatesOwnership() {
        var item=item(A,"AXES","PHYSICAL_PRODUCT");
        var color=axis(item,"COLOR_AXIS","SINGLE_SELECT");var size=axis(item,"SIZE_AXIS","TEXT");
        var red=option(color,"RED");var blue=option(color,"BLUE");
        var wrongAttr=attribute(A,"WRONG_AXIS_OPTION","SINGLE_SELECT");var wrong=option(wrongAttr,"WRONG");
        var colorRed=axisJson(color,"SINGLE_SELECT","\""+red+"\"");
        var colorBlue=axisJson(color,"SINGLE_SELECT","\""+blue+"\"");
        var large=axisJson(size,"TEXT","\"large\"");var small=axisJson(size,"TEXT","\"small\"");
        var first=create(A,body(item,"RED-L","EA",null,null,"["+colorRed+","+large+"]"));
        request(A).body(body(item,"DUP-AXES","EA",null,null,"["+large+","+colorRed+"]")).post("/api/v1/variants/create").then().statusCode(409);
        create(A,body(item,"BLUE-L","EA",null,null,"["+large+","+colorBlue+"]"));
        create(A,body(item,"RED-S","EA",null,null,"["+small+","+colorRed+"]"));
        request(A).body(body(item,"MISSING","EA",null,null,"["+large+"]")).post("/api/v1/variants/create").then().statusCode(400);
        request(A).body(body(item,"WRONG","EA",null,null,"["+large+","+axisJson(color,"SINGLE_SELECT","\""+wrong+"\"")+"]"))
                .post("/api/v1/variants/create").then().statusCode(404);
        request(A).body(body(item,"TYPE","EA",null,null,"["+large+","+axisJson(color,"TEXT","\"red\"")+"]"))
                .post("/api/v1/variants/create").then().statusCode(400);
        request(A).get("/api/v1/variants/list?itemId="+item).then().statusCode(200).body("data.total",equalTo(3));
        assertEquals(2L,queryCount("select count(*) as count from catalog_variant_attribute_values where variant_id=$1",first));
    }

    @Test void patchRecomputesPresentationHashAndProtectsUsedIdentity() {
        var item=item(A,"PATCH_VARIANT","PHYSICAL_PRODUCT");
        var first=create(A,body(item,"PATCH-1","EA","0.5","KGM","[]"));create(A,body(item,"PATCH-2","EA","2","KGM","[]"));
        var originalHash=hash(first);
        request(A).body("{\"contentQuantity\":1}").patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(200);
        assertNotEquals(originalHash,hash(first));
        var newHash=hash(first);
        request(A).body("{\"contentQuantity\":2}").patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(409);
        assertEquals(newHash,hash(first));
        request(A).body("{\"contentQuantity\":1.000000000}").patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(200);
        assertEquals(2L,queryCount("select count(*) as count from outbox_events where aggregate_id=$1",first));
        request(A).body("{\"contentQuantity\":null}").patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(400);
        request(A).body("{\"contentQuantity\":null,\"contentUnitOfMeasureCode\":null}").patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(200);
        setVariantStatus(first,"ACTIVE");
        request(A).body(Map.of("sku","NEW-SKU")).patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(409);
        request(A).body(Map.of("unitOfMeasureCode","KGM")).patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(409);
        request(A).body(Map.of("name","Descriptive")).patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(200);
        setVariantStatus(first,"ARCHIVED");
        request(A).body(Map.of("name","Rejected")).patch("/api/v1/variants/update/"+item+"/"+first).then().statusCode(409);
    }

    @Test void invalidUnitsAndQuantityFailBeforeMutationAndReadsRemainAvailable() {
        var item=item(A,"INVALID_VARIANT","PHYSICAL_PRODUCT");
        request(A).body(body(item,"BAD-UNIT","UNKNOWN",null,null,"[]")).post("/api/v1/variants/create").then().statusCode(400);
        request(A).body(body(item,"DOWN-UNIT","DOWN",null,null,"[]")).post("/api/v1/variants/create").then().statusCode(503);
        request(A).body(body(item,"BAD-QTY","EA","-1","KGM","[]")).post("/api/v1/variants/create").then().statusCode(400);
        request(A).body(body(item,"BAD-PAIR","EA","1",null,"[]")).post("/api/v1/variants/create").then().statusCode(400);
        request(A).body(body(item,"BAD-PRECISION","EA","0.123456789","KGM","[]")).post("/api/v1/variants/create").then().statusCode(400);
        var id=create(A,body(item,"VALID-UNIT","EA","1234567890123456.12345678","KGM","[]"));
        when(measurement.requireActiveUnit(anyString())).thenReturn(Uni.createFrom().failure(new CatalogException(CatalogException.Kind.UNAVAILABLE,"MEASUREMENT_UNAVAILABLE")));
        request(A).get("/api/v1/variants/get/"+item+"/"+id).then().statusCode(200).body(containsString("1234567890123456.12345678"));
        request(A).body(Map.of("name","Still editable")).patch("/api/v1/variants/update/"+item+"/"+id).then().statusCode(200);
        pool.preparedQuery("update catalog_items set status='ARCHIVED' where id=$1").execute(Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5));
        request(A).body(Map.of("name","No")).patch("/api/v1/variants/update/"+item+"/"+id).then().statusCode(409);
        request(A).body(body(item,"ARCHIVED-PARENT","EA",null,null,"[]")).post("/api/v1/variants/create").then().statusCode(409);
    }

    @Test void concurrentIdentityConflictAndInheritedBrands() {
        var item=item(A,"VARIANT_RACE","PHYSICAL_PRODUCT");
        var brand1=brand("VARIANT_BRAND1");var brand2=brand("VARIANT_BRAND2");
        request(A).body(Map.of("brandIds",List.of(brand1,brand2))).put("/api/v1/item-brands/replace/"+item).then().statusCode(200);
        var first=CompletableFuture.supplyAsync(()->request(A).body(body(item,"RACE1","EA",null,null,"[]")).post("/api/v1/variants/create").statusCode());
        var second=CompletableFuture.supplyAsync(()->request(A).body(body(item,"RACE2","EA",null,null,"[]")).post("/api/v1/variants/create").statusCode());
        assertEquals(Set.of(201,409),Set.of(first.join(),second.join()));
        var id=request(A).get("/api/v1/variants/list?itemId="+item).then().statusCode(200).body("data.total",equalTo(1))
                .body("data.items[0].brandIds",containsInAnyOrder(brand1,brand2)).extract().<String>path("data.items[0].id");
        request(A).delete("/api/v1/item-brands/remove/"+item+"/"+brand1).then().statusCode(200);
        request(A).get("/api/v1/variants/get/"+item+"/"+id).then().statusCode(200).body("data.brandIds",contains(brand2));
    }

    private String body(String item,String sku,String unit,String qty,String contentUnit,String axes) {
        return "{\"itemId\":\"%s\",\"sku\":\"%s\",\"unitOfMeasureCode\":\"%s\",\"contentQuantity\":%s,\"contentUnitOfMeasureCode\":%s,\"axisValues\":%s}"
                .formatted(item,sku,unit,qty==null?"null":qty,contentUnit==null?"null":"\""+contentUnit+"\"",axes);
    }
    private String axisJson(String id,String type,String value) {
        return "{\"attributeId\":\"%s\",\"value\":{\"type\":\"%s\",\"value\":%s}}".formatted(id,type,value);
    }
    private String create(String company,String body) { return request(company).body(body).post("/api/v1/variants/create").then().log().ifValidationFails()
            .statusCode(201).extract().path("data.id"); }
    private String item(String company,String code,String type) { return request(company).body(Map.of("code",code,"name",code,"itemType",type))
            .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id"); }
    private String attribute(String company,String code,String type) { return request(company).body(Map.of("code",code,"name",code,"dataType",type))
            .post("/api/v1/attribute-definitions/create").then().statusCode(201).extract().path("data.id"); }
    private String axis(String item,String code,String type) {
        var id=attribute(A,code,type);
        request(A).body(Map.of("scope","VARIANT","isRequired",true,"isVariantAxis",true))
                .put("/api/v1/item-attribute-configurations/set/"+item+"/"+id).then().statusCode(200);return id;
    }
    private String option(String attr,String code) { return request(A).body(Map.of("attributeId",attr,"code",code,"label",code))
            .post("/api/v1/attribute-options/create").then().statusCode(201).extract().path("data.id"); }
    private String brand(String code) { return request(A).body(Map.of("code",code,"name",code))
            .post("/api/v1/brands/create").then().statusCode(201).extract().path("data.id"); }
    private long queryCount(String sql,String id) { return pool.preparedQuery(sql).execute(Tuple.of(UUID.fromString(id)))
            .await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private String hash(String id) { return pool.preparedQuery("select combination_key from catalog_item_variants where id=$1")
            .execute(Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getString("combination_key"); }
    private void setVariantStatus(String id,String status) { pool.preparedQuery("update catalog_item_variants set status=cast($1 as catalog_status) where id=$2")
            .execute(Tuple.of(status,UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)); }
    private RequestSpecification request(String company) { return given().header("Company-Id",company).header("Authorized-Company-Ids",company)
            .header("User-Id","variant-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
