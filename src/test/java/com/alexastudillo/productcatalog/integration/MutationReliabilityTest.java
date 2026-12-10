package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import io.restassured.specification.RequestSpecification;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(MutationReliabilityTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class,restrictToAnnotatedClass=true)
class MutationReliabilityTest {
    public static class Profile extends InfrastructureProfile {
        @Override public Map<String,String> getConfigOverrides() {
            return Map.of("product-catalog.outbox.mode","stored-only","product-catalog.database.lock-timeout","500ms",
                    "product-catalog.database.statement-timeout","2s","product-catalog.database.operation-timeout","5s");
        }
    }
    private static final String A="00000000-0000-0000-0000-000000000001";
    @Inject PgPool pool;
    @Inject TransactionPort tx;

    @Test void simultaneousNaturalKeyRetryCreatesOneRowAndOneEvent() {
        var body="{\"code\":\"RETRY-ITEM\",\"name\":\"Retry\",\"itemType\":\"SERVICE\"}";
        var first=CompletableFuture.supplyAsync(()->request().body(body).post("/api/v1/catalog-items/create").statusCode());
        var second=CompletableFuture.supplyAsync(()->request().body(body).post("/api/v1/catalog-items/create").statusCode());
        assertEquals(Set.of(201,409),Set.of(first.join(),second.join()));
        var id=request().queryParam("code","RETRY-ITEM").get("/api/v1/catalog-items/list").then().statusCode(200).body("data.total",equalTo(1))
                .extract().<String>path("data.items[0].id");
        assertEquals(1L,eventCount(id));
    }

    @Test void blockedRowLockReturnsSanitized503WithoutPartialWrite() throws Exception {
        var id=request().body(Map.of("code","LOCKED","name","Original","itemType","SERVICE")).post("/api/v1/catalog-items/create")
                .then().statusCode(201).extract().<String>path("data.id");
        var ready=new CompletableFuture<Void>();var release=new CompletableFuture<Void>();
        var holder=pool.withTransaction(connection -> connection.preparedQuery("select id from catalog_items where id=$1 for update")
                .execute(Tuple.of(UUID.fromString(id))).invoke(rows -> ready.complete(null))
                .chain(() -> Uni.createFrom().completionStage(release))).subscribeAsCompletionStage();
        ready.get(5,TimeUnit.SECONDS);
        try {
            request().body(Map.of("name","Should not commit")).patch("/api/v1/catalog-items/update/"+id).then().log().ifValidationFails()
                    .statusCode(503).body("code",equalTo("DATABASE_TIMEOUT"));
        } finally { release.complete(null); }
        holder.get(5,TimeUnit.SECONDS);
        request().get("/api/v1/catalog-items/get/"+id).then().statusCode(200).body("data.name",equalTo("Original"));
        assertEquals(1L,eventCount(id));
    }

    @Test @RunOnVertxContext
    void statementTimeoutAndAmbiguousCommitFailureAreNotRetried(UniAsserter asserter) {
        asserter.assertFailedWith(() -> tx.read(() -> Panache.getSession().chain(session ->
                session.createNativeQuery("select 1 from pg_sleep(3)",Integer.class).getSingleResult())), error -> {
            var failure=assertInstanceOf(CatalogException.class,error);assertEquals("DATABASE_TIMEOUT",failure.code());
        });
        var calls=new AtomicInteger();
        asserter.assertFailedWith(() -> tx.write(() -> {
            calls.incrementAndGet();
            return Uni.createFrom().failure(new io.vertx.pgclient.PgException("private detail","ERROR","08007","unknown commit"));
        }), error -> {
            var failure=assertInstanceOf(CatalogException.class,error);assertEquals("DATABASE_UNAVAILABLE",failure.code());
            assertEquals(1,calls.get());
        });
    }

    @Test void categoryAndOptionNaturalKeyRecoveryFiltersAreScoped() {
        var cat=request().body(Map.of("code","RECOVER-CAT","name","Category")).post("/api/v1/categories/create")
                .then().statusCode(201).extract().<String>path("data.id");
        request().queryParam("code"," RECOVER-CAT ").get("/api/v1/categories/list").then().statusCode(200)
                .body("data.items[0].id",equalTo(cat)).body("data.total",equalTo(1));
        var attr=request().body(Map.of("code","RECOVER-ATTR","name","Attribute","dataType","SINGLE_SELECT"))
                .post("/api/v1/attribute-definitions/create").then().statusCode(201).extract().<String>path("data.id");

        var option=request().body(Map.of("attributeId",attr,"code","RECOVER-OPTION","label","Option")).post("/api/v1/attribute-options/create").then().statusCode(201).extract().<String>path("data.id");
        request().queryParam("code"," RECOVER-OPTION ").get("/api/v1/attribute-options/list?attributeId="+attr).then().statusCode(200)
                .body("data.items[0].id",equalTo(option)).body("data.total",equalTo(1));
    }
    private long eventCount(String id) { return pool.preparedQuery("select count(*) as count from outbox_events where aggregate_id=$1")
            .execute(Tuple.of(UUID.fromString(id))).await().atMost(Duration.ofSeconds(5)).iterator().next().getLong("count"); }
    private RequestSpecification request() { return given().header("Company-Id",A).header("Authorized-Company-Ids",A)
            .header("User-Id","system:reliability").header("Process-Id","00000000-0000-0000-0000-000000000003").contentType("application/json"); }
}
