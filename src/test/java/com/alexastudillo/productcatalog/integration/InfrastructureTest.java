package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.RunOnVertxContext;
import io.quarkus.test.vertx.UniAsserter;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.URL;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
@QuarkusTest
@TestProfile(InfrastructureProfile.class)
@QuarkusTestResource(value = IsolatedInfrastructure.class, restrictToAnnotatedClass = true)
class InfrastructureTest {
    @Inject
    PgPool pool;

    @TestHTTPResource(value = "health/live", management = true)
    URL liveness;

    @Test
    void managementDoesNotRequireBusinessHeaders() {
        given().when().get(liveness).then().statusCode(200);
    }

    @Test
    void requestContextIsInjectedAndIsolated() {
        var first = "00000000-0000-0000-0000-000000000001";
        var second = "00000000-0000-0000-0000-000000000002";
        given().header("Company-Id", first).when().get("/test/request-context")
                .then().statusCode(200).body(equalTo(first));
        given().header("Company-Id", second).when().get("/test/request-context")
                .then().statusCode(200).body(equalTo(second));
        given().when().get("/test/request-context").then().statusCode(400);
        given().header("X-Company-Id", first).when().get("/test/request-context")
                .then().statusCode(400);
    }

    @Test
    @RunOnVertxContext
    void reactivePostgresAndFlywayShareDatabase(UniAsserter asserter) {
        asserter.assertThat(() -> pool.query("select current_setting('server_version_num')::int / 10000 = 19 as valid")
                .execute(), rows -> assertTrue(rows.iterator().next().getBoolean("valid")));
        asserter.assertThat(() -> pool.query("select to_regclass('public.flyway_schema_history') is not null as valid")
                .execute(), rows -> assertTrue(rows.iterator().next().getBoolean("valid")));
    }

    @Test
    void rabbitMqIsReachable() throws Exception {
        var factory = new com.rabbitmq.client.ConnectionFactory();
        factory.setUri(IsolatedInfrastructure.rabbitUri());
        try (var connection = factory.newConnection()) {
            assertTrue(connection.isOpen());
        }
    }
}
