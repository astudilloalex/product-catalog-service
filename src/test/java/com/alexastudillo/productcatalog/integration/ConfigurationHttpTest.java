package com.alexastudillo.productcatalog.integration;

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
import java.util.concurrent.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class ConfigurationHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @Inject PgPool pool;

    @Test void configuresTypedItemAndVariantAttributesWithStableOrderingAndNoops() {
        var item=item("CONFIGURED");var material=attribute(A,"MATERIAL","TEXT");
        var size=attribute(A,"SIZE","SINGLE_SELECT");var weight=attribute(A,"WEIGHT","DECIMAL");
        var multi=attribute(A,"MULTI","MULTI_SELECT");
        put(item,material,"ITEM",true,false,2).then().statusCode(200);
        put(item,size,"VARIANT",true,true,1).then().statusCode(200).body("data.isVariantAxis",equalTo(true));
        put(item,weight,"VARIANT",false,false,3).then().statusCode(200);
        request(A).get("/api/v1/item-attribute-configurations/list?itemId="+item).then().statusCode(200).body("data.attributeId",contains(size,material,weight));
        var stamp=request(A).get("/api/v1/item-attribute-configurations/list?itemId="+item).then().statusCode(200).extract().jsonPath().getString("data[0].updatedAt");
        put(item,size,"VARIANT",true,true,1).then().statusCode(200).body("data.updatedAt",equalTo(stamp));
        assertEquals(3,eventCount(item));
        put(item,multi,"VARIANT",true,true,4).then().statusCode(400);
        put(item,multi,"ITEM",true,true,4).then().statusCode(400);
        put(item,multi,"VARIANT",false,true,4).then().statusCode(400);
        request(A).body(Map.of("sortOrder",5)).patch("/api/v1/item-attribute-configurations/update/"+item+"/"+material).then().statusCode(200).body("data.sortOrder",equalTo(5));
        request(A).delete("/api/v1/item-attribute-configurations/remove/"+item+"/"+weight).then().statusCode(200);
        request(A).delete("/api/v1/item-attribute-configurations/remove/"+item+"/"+weight).then().statusCode(200);
        assertEquals(5,eventCount(item));
    }

    @Test void inactiveAndForeignDefinitionsAndArchivedItemsAreRejected() {
        var item=item("GUARDS");var attr=attribute(A,"ACTIVE_DEF","TEXT");
        var other=attribute(B,"FOREIGN_DEF","TEXT");
        put(item,other,"ITEM",false,false,0).then().statusCode(404);
        put(item,attr,"ITEM",false,false,0).then().statusCode(200);
        request(A).post("/api/v1/attribute-definitions/deactivate/"+attr).then().statusCode(200);
        request(A).get("/api/v1/item-attribute-configurations/list?itemId="+item).then().statusCode(200).body("data.attributeId",contains(attr));
        put(item,attr,"ITEM",false,false,0).then().statusCode(200);
        request(A).body(Map.of("isRequired",true)).patch("/api/v1/item-attribute-configurations/update/"+item+"/"+attr).then().statusCode(409);
        var inactive=attribute(A,"INACTIVE_DEF","TEXT");
        request(A).post("/api/v1/attribute-definitions/deactivate/"+inactive).then().statusCode(200);
        put(item,inactive,"ITEM",false,false,0).then().statusCode(409);
        request(B).get("/api/v1/item-attribute-configurations/list?itemId="+item).then().statusCode(404);
        setStatus(item,"ARCHIVED");
        request(A).delete("/api/v1/item-attribute-configurations/remove/"+item+"/"+attr).then().statusCode(409);
    }

    @Test void valuesAndActiveInvariantsPreventUnsafeReconfiguration() {
        var item=item("VALUES");var attr=attribute(A,"VALUE_DEF","TEXT");
        var required=attribute(A,"REQUIRED_DEF","TEXT");
        put(item,attr,"ITEM",false,false,0).then().statusCode(200);
        pool.preparedQuery("""
            insert into catalog_item_attribute_values(company_id,catalog_item_id,attribute_id,text_value,created_at,created_by,updated_at,updated_by)
            values($1,$2,$3,'existing',now(),'fixture',now(),'fixture')
            """).execute(Tuple.of(UUID.fromString(A),UUID.fromString(item),UUID.fromString(attr))).await().atMost(Duration.ofSeconds(5));
        request(A).body(Map.of("scope","VARIANT")).patch("/api/v1/item-attribute-configurations/update/"+item+"/"+attr).then().statusCode(409).body("code",equalTo("CONFIGURATION_HAS_VALUES"));
        request(A).delete("/api/v1/item-attribute-configurations/remove/"+item+"/"+attr).then().statusCode(409);
        setStatus(item,"ACTIVE");
        put(item,required,"ITEM",true,false,0).then().statusCode(409).body("code",equalTo("ACTIVE_ITEM_REQUIRES_VALUE"));
        request(A).body(Map.of("isRequired",true)).patch("/api/v1/item-attribute-configurations/update/"+item+"/"+attr).then().statusCode(200);
        var variant=attribute(A,"VARIANT_DEF","TEXT");
        pool.preparedQuery(variantInsert("ACTIVE")).execute(Tuple.of(UUID.fromString(A),UUID.fromString(item),"ACTIVE-SKU"))
                .await().atMost(Duration.ofSeconds(5));
        put(item,variant,"VARIANT",true,false,0).then().statusCode(409).body("code",equalTo("ACTIVE_VARIANT_REQUIRES_VALUE"));
    }

    @Test void variantCreationHoldingItemLockFencesNewAxis() throws Exception {
        var item=item("RACE");var axis=attribute(A,"RACE_AXIS","TEXT");
        var ready=new CompletableFuture<Void>();var release=new CompletableFuture<Void>();
        var holder=pool.withTransaction(connection -> connection.preparedQuery("select id from catalog_items where id=$1 for update")
                .execute(Tuple.of(UUID.fromString(item))).invoke(rows -> ready.complete(null))
                .chain(() -> Uni.createFrom().completionStage(release))
                .chain(() -> connection.preparedQuery(variantInsert("DRAFT")).execute(Tuple.of(UUID.fromString(A),UUID.fromString(item),"RACE-SKU"))))
                .subscribeAsCompletionStage();
        ready.get(5,TimeUnit.SECONDS);
        var update=CompletableFuture.supplyAsync(() -> request(A).body("{\"scope\":\"VARIANT\",\"isRequired\":true,\"isVariantAxis\":true}")
                .put("/api/v1/item-attribute-configurations/set/"+item+"/"+axis).statusCode());
        release.complete(null);
        holder.get(5,TimeUnit.SECONDS);
        assertEquals(409,update.get(10,TimeUnit.SECONDS));
        request(A).get("/api/v1/item-attribute-configurations/list?itemId="+item).then().statusCode(200).body("data",hasSize(0));
    }

    private String variantInsert(String status) {
        return """
            insert into catalog_item_variants(company_id,catalog_item_id,sku,unit_of_measure_code,combination_key,status,
              created_at,created_by,updated_at,updated_by)
            values($1,$2,$3,'EA',repeat('a',64),'%s',now(),'fixture',now(),'fixture')
            """.formatted(status);
    }
    private io.restassured.response.Response put(String item,String attr,String scope,boolean required,boolean axis,int order) {
        return request(A).body(Map.of("scope",scope,"isRequired",required,"isVariantAxis",axis,"sortOrder",order)).put("/api/v1/item-attribute-configurations/set/"+item+"/"+attr);
    }
    private String item(String code) {
        return request(A).body(Map.of("code",code,"name",code,"itemType","PHYSICAL_PRODUCT"))
                .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id");
    }
    private String attribute(String company,String code,String type) {
        return request(company).body(Map.of("code",code,"name",code,"dataType",type))
                .post("/api/v1/attribute-definitions/create").then().statusCode(201).extract().path("data.id");
    }
    private void setStatus(String item,String status) {
        pool.preparedQuery("update catalog_items set status=cast($1 as catalog_status) where id=$2")
                .execute(Tuple.of(status,UUID.fromString(item))).await().atMost(Duration.ofSeconds(5));
    }
    private long eventCount(String item) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type='catalog.item.attribute-configuration-changed.v1'")
                .execute(Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count");
    }
    private RequestSpecification request(String company) { return given().header("Company-Id",company).header("Authorized-Company-Ids",company)
            .header("User-Id","config-operator").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
