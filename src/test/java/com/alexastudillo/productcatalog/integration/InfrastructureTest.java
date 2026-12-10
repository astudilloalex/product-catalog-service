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

    @TestHTTPResource(value = "health/ready", management = true)
    URL readiness;
    @TestHTTPResource(value = "metrics", management = true)
    URL metrics;

    @Test
    void deliveryContractIsObservable() {
        given().get(readiness).then().statusCode(200)
                .body("checks.find { it.name == 'catalog-database' }.status", equalTo("UP"))
                .body("checks.find { it.name == 'catalog-broker' }.status", equalTo("UP"));
        var company = "00000000-0000-0000-0000-000000000001";
        given().header("Authorized-Company-Ids", company).header("User-Id", "test-actor")
                .header("Process-Id", company).get("/v1/companies/" + company + "/catalog-items")
                .then().statusCode(200);
        given().get(metrics).then().statusCode(200)
                .body(org.hamcrest.Matchers.containsString("catalog_database_operation"))
                .body(org.hamcrest.Matchers.containsString("http_server_requests"));
        given().get("/q/openapi").then().statusCode(200)
                .body(org.hamcrest.Matchers.containsString("/v1/catalog-items/search"));
    }

    @Test
    void managementDoesNotRequireBusinessHeaders() {
        given().when().get(liveness).then().log().ifValidationFails().statusCode(200);
    }

    @Test
    void requestContextIsInjectedAndIsolated() {
        var first = "00000000-0000-0000-0000-000000000001";
        var second = "00000000-0000-0000-0000-000000000002";
        var process = "00000000-0000-0000-0000-000000000003";
        var base = "/v1/companies/";
        given().header("Company-Id", first).header("Authorized-Company-Ids", first)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(base + first + "/test-context").then().log().ifValidationFails().statusCode(200)
                .header("Process-Id", process).body("data", equalTo(first));
        given().header("Authorized-Company-Ids", second).header("User-Id", "123")
                .header("Process-Id", process).get(base + second + "/test-context")
                .then().log().ifValidationFails().statusCode(200).body("data", equalTo(second));
        given().get(base + first + "/test-context").then().log().ifValidationFails().statusCode(400);
        given().header("Company-Id", first).header("Authorized-Company-Ids", first + "," + second)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(base + second + "/test-context").then().log().ifValidationFails().statusCode(404).body("code", equalTo("NOT_FOUND"));
        given().header("X-Company-Id", first).header("Authorized-Company-Ids", second)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(base + first + "/test-context").then().log().ifValidationFails().statusCode(404);
    }

    @Test
    void rejectsUnknownJsonFieldsAndInvalidDtos() {
        var first = "00000000-0000-0000-0000-000000000001";
        var path = "/v1/companies/" + first + "/test-context";
        for (var body : java.util.List.of("{\"name\":\"valid\",\"extra\":true}", "{\"name\":\"\"}")) {
            given().header("Authorized-Company-Ids", first).header("User-Id", "123")
                    .header("Process-Id", first).contentType("application/json").body(body)
                    .post(path).then().log().ifValidationFails().statusCode(400).body("status", equalTo(400));
        }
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
