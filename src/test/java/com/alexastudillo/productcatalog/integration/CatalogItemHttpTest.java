package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class, restrictToAnnotatedClass=true)
class CatalogItemHttpTest {
    private static final String A = "00000000-0000-0000-0000-000000000001";
    private static final String B = "00000000-0000-0000-0000-000000000002";
    private static final String PROCESS = "00000000-0000-0000-0000-000000000003";
    @Inject PgPool pool;

    @Test void createsAllTypesAndIsolatesNaturalKeysAndReads() {
        for (var type : java.util.List.of("PHYSICAL_PRODUCT", "DIGITAL_PRODUCT", "SERVICE")) {
            var id = create(A, " " + type + " ", type, type);
            assertEquals(7, UUID.fromString(id).version());
            request(A).get("/api/v1/catalog-items/get/"+id).then().statusCode(200)
                    .body("data.code", equalTo(type)).body("data.itemType", equalTo(type))
                    .body("data.status", equalTo("DRAFT")).body("data.createdBy", equalTo("employee-42"));
            request(B).get("/api/v1/catalog-items/get/"+id).then().statusCode(404).body("code", equalTo("NOT_FOUND"));
        }
        create(B, "SERVICE", "Other", "SERVICE");
        request(A).body(createBody(" SERVICE ", "Duplicate", "SERVICE")).post("/api/v1/catalog-items/create").then()
                .statusCode(409).body("code", equalTo("DATA_CONFLICT"));
        request(A).queryParam("code","SERVICE").get("/api/v1/catalog-items/list").then().statusCode(200)
                .body("data.total", equalTo(1)).body("data.items[0].companyId", equalTo(A));
        assertEquals(1L, pool.preparedQuery("select count(*) as total from outbox_events where company_id=$1 and payload->'after'->>'code'='SERVICE'")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(A))).await().atMost(Duration.ofSeconds(5))
                .iterator().next().getLong("total"));
    }

    @Test void explicitNullClearsDescriptionAndNoOpPreservesAuditAndOutbox() {
        var id = create(A,"PATCH","Patch","SERVICE");
        var initial = request(A).get("/api/v1/catalog-items/get/"+id).then().statusCode(200).extract().jsonPath();
        var noOp = request(A).body("{}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(200).extract().jsonPath();
        assertEquals(initial.getString("data.updatedAt"), noOp.getString("data.updatedAt"));
        assertEquals(1, eventCount(id));
        request(A).body("{\"description\":null}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(200)
                .body("data.description", nullValue()).body("data.name", equalTo("Patch"));
        assertEquals(2, eventCount(id));
        request(A).body("{\"description\":null}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(200);
        assertEquals(2, eventCount(id));
    }

    @Test void invalidImmutableAndArchivedChangesAreRejected() {
        request(A).body(createBody(" ", "Invalid", "SERVICE")).post("/api/v1/catalog-items/create").then().statusCode(400);
        request(A).body(createBody("LONG".repeat(17), "Invalid", "SERVICE")).post("/api/v1/catalog-items/create").then().statusCode(400);
        request(A).body(createBody("BADTYPE", "Invalid", "UNKNOWN")).post("/api/v1/catalog-items/create").then().statusCode(400);
        var id = create(A, "IMMUTABLE", "Immutable", "SERVICE");
        request(A).body("{\"itemType\":\"DIGITAL_PRODUCT\"}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(400);
        request(A).body("{\"name\":null}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(400);
        setStatus(id,"ACTIVE");
        request(A).body("{\"code\":\"NEW\"}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(409);
        setStatus(id,"ARCHIVED");
        request(A).body("{\"name\":\"New name\"}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(409);
        assertEquals(1, eventCount(id));
    }

    @Test void concurrentDisjointPatchesPreserveBothChanges() {
        var id = create(A, "CONCURRENT", "Original", "SERVICE");
        var first = CompletableFuture.runAsync(() -> request(A).body("{\"name\":\"Changed\"}")
                .patch("/api/v1/catalog-items/update/"+id).then().statusCode(200));
        var second = CompletableFuture.runAsync(() -> request(A).body("{\"description\":\"New description\"}")
                .patch("/api/v1/catalog-items/update/"+id).then().statusCode(200));
        CompletableFuture.allOf(first,second).join();
        request(A).get("/api/v1/catalog-items/get/"+id).then().statusCode(200)
                .body("data.name",equalTo("Changed")).body("data.description",equalTo("New description"));
        assertEquals(3,eventCount(id));
    }

    @Test void filtersAndPaginationAreStable() {
        create(A,"PAGE1","Page Alpha","DIGITAL_PRODUCT");
        create(A,"PAGE2","Page Alpha","DIGITAL_PRODUCT");
        var first = request(A).queryParam("name","page alpha").queryParam("itemType","DIGITAL_PRODUCT")
                .queryParam("status","DRAFT").queryParam("limit",1).get("/api/v1/catalog-items/list").then().statusCode(200)
                .body("data.total",equalTo(2)).extract().path("data.items[0].id");
        var repeated = request(A).queryParam("name","page alpha").queryParam("limit",1)
                .get("/api/v1/catalog-items/list").then().statusCode(200).extract().path("data.items[0].id");
        assertEquals(first,repeated);
        request(A).queryParam("name","page alpha").queryParam("page",1).queryParam("limit",1)
                .get("/api/v1/catalog-items/list").then().statusCode(200).body("data.items[0].id",not(equalTo(first)));
        request(A).queryParam("limit",101).get("/api/v1/catalog-items/list").then().statusCode(400);
        request(A).queryParam("page","invalid").get("/api/v1/catalog-items/list").then().statusCode(400);
    }

    @Test void selectedCompanyComesOnlyFromHeadersAndResourceIdComesFromPath() {
        var id=create(A,"HEADER-ONLY","Original","SERVICE");
        scoped(A).get("/api/v1/catalog-items/list").then().statusCode(400).body("code",equalTo("MISSING_COMPANY_ID"));
        scoped(A).header("Company-Id",B).get("/api/v1/catalog-items/get/"+id).then().statusCode(404);
        scoped(A+","+B).header("Company-Id",A).get("/api/v1/catalog-items/get/"+id)
                .then().statusCode(200).body("data.companyId",equalTo(A));
        scoped(A+","+B).header("Company-Id",B).get("/api/v1/catalog-items/get/"+id).then().statusCode(404);
        request(A).queryParam("companyId",B).get("/api/v1/catalog-items/list").then().statusCode(400);
        request(A).body("{\"companyId\":\""+B+"\",\"name\":\"Rejected\"}")
                .patch("/api/v1/catalog-items/update/"+id).then().statusCode(400);
        request(A).body("{\"itemId\":\""+id+"\",\"name\":\"Rejected\"}")
                .patch("/api/v1/catalog-items/update/"+id).then().statusCode(400);
        request(A).body("{\"name\":\"Updated\"}").patch("/api/v1/catalog-items/update/"+id).then().statusCode(200)
                .body("data.name",equalTo("Updated"));
        request(A).get("/v1/companies/"+A+"/catalog-items/"+id).then().statusCode(404);
        assertEquals(2,eventCount(id));
    }

    private String create(String company, String code, String name, String type) {
        return request(company).body(createBody(code,name,type)).post("/api/v1/catalog-items/create").then().log().ifValidationFails()
                .statusCode(201).extract().path("data.id");
    }
    private String createBody(String code,String name,String type) {
        return "{\"code\":\"%s\",\"name\":\"%s\",\"description\":\"Description\",\"itemType\":\"%s\"}".formatted(code,name,type);
    }
    private RequestSpecification request(String company) { return scoped(company).header("Company-Id",company); }
    private RequestSpecification scoped(String company) {
        return given().header("Authorized-Company-Ids",company).header("User-Id","employee-42")
                .header("Process-Id",PROCESS).contentType("application/json");
    }
    private long eventCount(String id) {
        return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5))
                .iterator().next().getLong("count");
    }
    private void setStatus(String id,String status) {
        pool.preparedQuery("update catalog_items set status=cast($1 as catalog_status) where id=$2")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(status,UUID.fromString(id))).await().atMost(Duration.ofSeconds(5));
    }
}
