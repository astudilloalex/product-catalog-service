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
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verifyNoInteractions;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class MediaHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @InjectMock MeasurementReferencePort measurement;
    @Inject PgPool pool;
    @BeforeEach void provider() { when(measurement.requireActiveUnit(anyString())).thenAnswer(call ->
            Uni.createFrom().item(new MeasurementReferencePort.UnitReference(call.getArgument(0),"COUNT"))); }

    @Test void generalAndVariantReferencesAreScopedOrderedAndPreviewed() {
        var item=item(A,"MEDIA");var variant=variant(A,item,"MEDIA-1","EA");var second=variant(A,item,"MEDIA-2","KGM");
        clearInvocations(measurement);
        var general=create(A,item,null,"https://unavailable.invalid/opaque",2);
        var specific=create(A,item,variant,"opaque:variant-1",1);
        var other=create(A,item,second,"opaque:variant-2",0);
        assertEquals(7,UUID.fromString(general).version());
        request(A).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.items.id",contains(other,specific,general));
        request(A).queryParam("variantId",variant).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.items.id",contains(specific));
        request(A).get("/api/v1/catalog-items/get/"+item).then().statusCode(200).body("data.mediaPreview.id",contains(general));
        request(A).get("/api/v1/variants/get/"+item+"/"+variant).then().statusCode(200).body("data.mediaPreview.id",contains(specific,general));
        verifyNoInteractions(measurement);
        var wrongItem=item(A,"OTHER_MEDIA");var wrongVariant=variant(A,wrongItem,"OTHER-MEDIA","EA");
        request(A).body(Map.of("itemId",item,"mediaReference","opaque:wrong","variantId",wrongVariant)).post("/api/v1/item-media/create").then().statusCode(404);
        var foreignItem=item(B,"MEDIA");var foreignVariant=variant(B,foreignItem,"MEDIA-1","EA");
        request(A).body(Map.of("itemId",item,"mediaReference","opaque:foreign","variantId",foreignVariant)).post("/api/v1/item-media/create").then().statusCode(404);
        request(B).get("/api/v1/item-media/get/"+foreignItem+"/"+general).then().statusCode(404);
        request(A).get("/api/v1/item-media/get/"+wrongItem+"/"+general).then().statusCode(404);
    }

    @Test void validationPatchAndLocalDeletionAreRetrySafe() {
        var item=item(A,"PATCH_MEDIA");
        for(var body:List.of(Map.of("mediaReference"," "),Map.of("mediaReference","x".repeat(2049)),
                Map.of("mediaReference","asset","altText","x".repeat(256)),Map.of("mediaReference","asset","sortOrder",-1))) {
            var invalid=new HashMap<String,Object>(body);invalid.put("itemId",item);
            request(A).body(invalid).post("/api/v1/item-media/create").then().statusCode(400);
        }
        var first=create(A,item,null,"opaque:first",0);var second=create(A,item,null,"opaque:second",0);
        // Equal order uses ID as stable tie-breaker.
        var ordered=new ArrayList<>(List.of(first,second));Collections.sort(ordered);
        request(A).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.items.id",contains(ordered.toArray(String[]::new)));
        var stamp=request(A).get("/api/v1/item-media/get/"+item+"/"+first).then().statusCode(200).extract().jsonPath().getString("data.updatedAt");
        request(A).body("{}").patch("/api/v1/item-media/update/"+item+"/"+first).then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        assertEquals(1L,eventCount(first,"MEDIA"));
        request(A).body(Map.of("variantId",first)).patch("/api/v1/item-media/update/"+item+"/"+first).then().statusCode(400);
        request(A).body(Map.of("altText","Description")).patch("/api/v1/item-media/update/"+item+"/"+first).then().statusCode(200);
        request(A).body("{\"altText\":null}").patch("/api/v1/item-media/update/"+item+"/"+first).then().statusCode(200).body("data.altText",nullValue());
        request(A).delete("/api/v1/item-media/delete/"+item+"/"+first).then().statusCode(200);
        request(A).delete("/api/v1/item-media/delete/"+item+"/"+first).then().statusCode(200);
        request(A).get("/api/v1/item-media/get/"+item+"/"+first).then().statusCode(404);
        request(A).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.items.id",contains(second));
        assertEquals(4L,eventCount(first,"MEDIA"));
        var removed=pool.preparedQuery("select payload->'before'->>'mediaReference' as reference from outbox_events where aggregate_id=$1 and event_type='catalog.media.removed.v1'")
                .execute(Tuple.of(UUID.fromString(first))).await().atMost(Duration.ofSeconds(5)).iterator().next().getString("reference");
        assertEquals("opaque:first",removed);
    }

    @Test void reorderIsWholeSetAtomicAndArchivedReferencesCannotChange() {
        var item=item(A,"ORDER_MEDIA");var variant=variant(A,item,"ORDER-MEDIA","EA");
        var a=create(A,item,null,"opaque:a",0);var b=create(A,item,variant,"opaque:b",1);var c=create(A,item,null,"opaque:c",2);
        request(A).body(Map.of("mediaIds",List.of(c,b,a))).put("/api/v1/item-media/reorder/"+item).then().statusCode(200)
                .body("data.id",contains(c,b,a)).body("data.sortOrder",contains(0,1,2));
        request(A).body(Map.of("mediaIds",List.of(c,b,a))).put("/api/v1/item-media/reorder/"+item).then().statusCode(200);
        assertEquals(1L,reorderEvents(item));
        request(A).body(Map.of("mediaIds",List.of(a,b))).put("/api/v1/item-media/reorder/"+item).then().statusCode(409);
        request(A).body(Map.of("mediaIds",List.of(a,a,c))).put("/api/v1/item-media/reorder/"+item).then().statusCode(400);
        request(A).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.items.id",contains(c,b,a));
        request(A).post("/api/v1/variants/archive/"+item+"/"+variant).then().statusCode(200);
        request(A).body(Map.of("mediaIds",List.of(b,c,a))).put("/api/v1/item-media/reorder/"+item).then().statusCode(409);
        request(A).body(Map.of("altText","No")).patch("/api/v1/item-media/update/"+item+"/"+b).then().statusCode(409);
        request(A).delete("/api/v1/item-media/delete/"+item+"/"+b).then().statusCode(409);
        request(A).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.items.id",contains(c,b,a));
        assertEquals(1L,reorderEvents(item));
        request(A).post("/api/v1/catalog-items/archive/"+item).then().statusCode(200);
        request(A).body(Map.of("itemId",item,"mediaReference","new")).post("/api/v1/item-media/create").then().statusCode(409);
        request(A).get("/api/v1/item-media/get/"+item+"/"+b).then().statusCode(200);
    }

    @Test void detailPreviewIsBoundedAndListRetainsAllReferences() {
        var item=item(A,"MEDIA_BOUND");
        for(int index=0;index<12;index++) create(A,item,null,"opaque:"+index,index);
        request(A).get("/api/v1/catalog-items/get/"+item).then().statusCode(200).body("data.mediaPreview",hasSize(10));
        request(A).queryParam("limit",5).get("/api/v1/item-media/list?itemId="+item).then().statusCode(200).body("data.total",equalTo(12)).body("data.items",hasSize(5));
    }

    private String create(String company,String item,String variant,String reference,int order) {
        var body=new LinkedHashMap<String,Object>();body.put("itemId",item);body.put("mediaReference",reference);body.put("sortOrder",order);
        if(variant!=null) body.put("variantId",variant);
        return request(company).body(body).post("/api/v1/item-media/create").then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private String item(String company,String code) { return request(company).body(Map.of("code",code,"name",code,"itemType","PHYSICAL_PRODUCT"))
            .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id"); }
    private String variant(String company,String item,String sku,String unit) { return request(company).body(Map.of("itemId",item,"sku",sku,"unitOfMeasureCode",unit))
            .post("/api/v1/variants/create").then().statusCode(201).extract().path("data.id"); }
    private long eventCount(String id,String type) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and aggregate_type=$2")
            .execute(Tuple.of(UUID.fromString(id),type)).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private long reorderEvents(String item) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type='catalog.item.media-reordered.v1'")
            .execute(Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private RequestSpecification request(String company) { return given().header("Company-Id",company).header("Authorized-Company-Ids",company)
            .header("User-Id","media-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
