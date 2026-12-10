package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class CategoryHttpTest {
    private static final String A="00000000-0000-0000-0000-000000000001";
    private static final String B="00000000-0000-0000-0000-000000000002";
    @Inject PgPool pool;

    @Test void treeOrderingReparentingAndCompanyIsolation() {
        var root=category(A,"ROOT",null,0);
        var second=category(A,"Z",root,2);
        var first=category(A,"A",root,1);
        var child=category(A,"CHILD",first,0);
        request(A).get("/api/v1/categories/get-tree/"+root).then().log().ifValidationFails().statusCode(200)
                .body("data.id",contains(root,first,child,second)).body("data[2].depth",equalTo(2))
                .body("data[2].ancestry",contains(root,first,child));
        request(A).queryParam("parentId",root).get("/api/v1/categories/list").then().statusCode(200)
                .body("data.items.id",contains(first,second));
        request(A).body(Map.of("parentId",child)).patch("/api/v1/categories/update/"+root).then().statusCode(409);
        request(A).body(Map.of("parentId",first)).patch("/api/v1/categories/update/"+first).then().statusCode(409);
        request(A).body(Map.of("parentId",second)).patch("/api/v1/categories/update/"+first).then().statusCode(200);
        request(A).get("/api/v1/categories/get-tree/"+root).then().statusCode(200)
                .body("data.id",contains(root,second,first,child)).body("data[3].depth",equalTo(3));
        request(A).body(Map.of("code"," ROOT ","name","Duplicate")).post("/api/v1/categories/create").then().statusCode(409);
        var foreign=category(B,"ROOT",null,0);
        request(A).body(Map.of("code","FOREIGN","name","Foreign","parentId",foreign)).post("/api/v1/categories/create").then().statusCode(404);
        request(A).get("/api/v1/categories/get/"+foreign).then().statusCode(404);
    }

    @Test void concurrentReparentCannotCreateCycle() {
        var one=category(A,"RACE1",null,0); var two=category(A,"RACE2",null,0);
        var first=CompletableFuture.supplyAsync(() -> request(A).body("{\"parentId\":\"%s\"}".formatted(two))
                .patch("/api/v1/categories/update/"+one).statusCode());
        var second=CompletableFuture.supplyAsync(() -> request(A).body("{\"parentId\":\"%s\"}".formatted(one))
                .patch("/api/v1/categories/update/"+two).statusCode());
        assertEquals(Set.of(200,409),Set.of(first.join(),second.join()));
    }

    @Test void inactiveParentRetainsVisibleChildrenButRejectsNewChild() {
        var root=category(A,"INACTIVE_PARENT",null,0);
        var child=category(A,"VISIBLE_CHILD",root,0);
        request(A).post("/api/v1/categories/deactivate/"+root).then().statusCode(200).body("data.isActive",equalTo(false));
        request(A).get("/api/v1/categories/get-tree/"+root).then().statusCode(200)
                .body("data.id",contains(root,child)).body("data[1].active",equalTo(true));
        request(A).body(Map.of("code","NEW_CHILD","name","New","parentId",root)).post("/api/v1/categories/create").then().statusCode(409);
        request(A).post("/api/v1/categories/deactivate/"+root).then().statusCode(200);
        request(A).post("/api/v1/categories/activate/"+root).then().statusCode(200);
        category(A,"NEW_CHILD",root,1);
    }

    @Test void associationSetIsAtomicIdempotentAuditedAndCompanyScoped() {
        var item=item(A); var one=category(A,"LINK1",null,0); var two=category(A,"LINK2",null,0);
        var inactive=category(A,"LINK3",null,0); var foreign=category(B,"LINK4",null,0);

        request(A).get("/api/v1/item-categories/list?itemId="+item).then().statusCode(200).body("data",hasSize(0));
        request(A).put("/api/v1/item-categories/add/"+item+"/"+one).then().log().ifValidationFails().statusCode(200)
                .body("data[0].categoryId",equalTo(one)).body("data[0].createdBy",equalTo("operator"));
        request(A).put("/api/v1/item-categories/add/"+item+"/"+one).then().statusCode(200);
        assertEquals(1,associationEvents(item));
        var event=pool.preparedQuery("select headers->>'actorId' as actor, payload->'after'->>0 as category from outbox_events where aggregate_id=$1 and event_type='catalog.item.categories-changed.v1'")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5)).iterator().next();
        assertEquals("operator",event.getString("actor"));
        assertEquals(one,event.getString("category"));
        request(A).post("/api/v1/categories/deactivate/"+one).then().statusCode(200);
        request(A).post("/api/v1/categories/deactivate/"+inactive).then().statusCode(200);
        request(A).put("/api/v1/item-categories/add/"+item+"/"+inactive).then().statusCode(409);
        request(A).put("/api/v1/item-categories/add/"+item+"/"+foreign).then().statusCode(404);
        request(A).body(Map.of("categoryIds",List.of(one,two))).put("/api/v1/item-categories/replace/"+item).then().statusCode(200).body("data",hasSize(2));
        request(A).body(Map.of("categoryIds",List.of(two,foreign))).put("/api/v1/item-categories/replace/"+item).then().statusCode(404);
        request(A).get("/api/v1/item-categories/list?itemId="+item).then().statusCode(200).body("data.categoryId",containsInAnyOrder(one,two));
        request(A).delete("/api/v1/item-categories/remove/"+item+"/"+one).then().statusCode(200).body("data.categoryId",contains(two));
        request(A).delete("/api/v1/item-categories/remove/"+item+"/"+one).then().statusCode(200);
        request(A).body(Map.of("categoryIds",List.of())).put("/api/v1/item-categories/replace/"+item).then().statusCode(200).body("data",hasSize(0));
        assertEquals(4,associationEvents(item));
        pool.preparedQuery("update catalog_items set status='ARCHIVED' where id=$1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5));
        request(A).put("/api/v1/item-categories/add/"+item+"/"+two).then().statusCode(409);
        request(B).get("/api/v1/item-categories/list?itemId="+item).then().statusCode(404);
    }

    private long associationEvents(String item) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1 and event_type='catalog.item.categories-changed.v1'")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(item))).await().atMost(Duration.ofSeconds(5))
                .iterator().next().getLong("count");
    }
    private String category(String company,String code,String parent,int order) {
        Map<String,Object> body=new LinkedHashMap<>(); body.put("code",code); body.put("name",code);
        body.put("sortOrder",order); if(parent!=null) body.put("parentId",parent);
        return request(company).body(body).post("/api/v1/categories/create").then().log().ifValidationFails().statusCode(201).extract().path("data.id");
    }
    private String item(String company) {
        return request(company).body(Map.of("code","CATEGORY_ITEM","name","Item","itemType","SERVICE"))
                .post("/api/v1/catalog-items/create").then().statusCode(201).extract().path("data.id");
    }
    private RequestSpecification request(String company) {
        return given().header("Company-Id",company).header("Authorized-Company-Ids",company).header("User-Id","operator")
                .header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json");
    }
}
