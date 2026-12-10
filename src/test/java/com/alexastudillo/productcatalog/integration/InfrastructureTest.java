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
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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
        given().header("Company-Id", company).header("Authorized-Company-Ids", company).header("User-Id", "test-actor")
                .header("Process-Id", company).get("/api/v1/catalog-items/list")
                .then().statusCode(200);
        given().get(metrics).then().statusCode(200)
                .body(org.hamcrest.Matchers.containsString("catalog_database_operation"))
                .body(org.hamcrest.Matchers.containsString("http_server_requests"));
        var paths = given().accept("application/json").get("/q/openapi").then().statusCode(200)
                .extract().jsonPath().getMap("paths");
        assertTrue(paths.containsKey("/api/v1/catalog-items/search"));
        org.junit.jupiter.api.Assertions.assertEquals(73, paths.size());
        assertTrue(paths.keySet().stream().allMatch(path -> path.toString().startsWith("/api/v1/")));
    }

    @Test
    void allSeventyFourDocumentedOperationsAreMountedAndRequireTrustedContext() {
        Map<String, Map<String, Object>> paths = given().accept("application/json").get("/q/openapi").then()
                .statusCode(200).extract().jsonPath().getMap("paths");
        int checked = 0;
        for (var entry : paths.entrySet()) {
            for (var verb : entry.getValue().keySet()) {
                if (!Set.of("get", "post", "put", "patch", "delete").contains(verb)) continue;
                assertContextRequired(verb, entry.getKey());
                checked++;
            }
        }
        org.junit.jupiter.api.Assertions.assertEquals(74, checked);
    }

    private void assertContextRequired(String verb, String path) {
        var company = "00000000-0000-0000-0000-000000000001";
        boolean multi = verb.equals("post")
                && Set.of("/api/v1/catalog-items/search", "/api/v1/catalog-items/group").contains(path);
        var request = given().header("User-Id", "route-contract").header("Process-Id", company)
                .contentType("application/json");
        if (!multi) request.header("Authorized-Company-Ids", company);
        if (Set.of("post", "patch", "put").contains(verb)) request.body("{}");
        request.request(verb.toUpperCase(Locale.ROOT), path.replaceAll("\\{[^}]+}", company)).then().log()
                .ifValidationFails().statusCode(400).header("Process-Id", company)
                .body("code", equalTo(multi ? "INVALID_COMPANY_SCOPE" : "MISSING_COMPANY_ID"));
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
        var path = "/api/v1/test-contexts/get";
        given().header("Company-Id", first).header("Authorized-Company-Ids", first + "," + second)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(path).then().log().ifValidationFails().statusCode(200)
                .header("Process-Id", process).body("data", equalTo(first));
        given().header("Company-Id", second).header("Authorized-Company-Ids", first + "," + second)
                .header("User-Id", "123").header("Process-Id", process).get(path)
                .then().log().ifValidationFails().statusCode(200).body("data", equalTo(second));
        given().get(path).then().log().ifValidationFails().statusCode(400);
        given().header("Authorized-Company-Ids", first)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(path).then().statusCode(400).body("code", equalTo("MISSING_COMPANY_ID"));
        given().header("Company-Id", second).header("Authorized-Company-Ids", first)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(path).then().statusCode(404).body("code", equalTo("NOT_FOUND"));
        given().header("X-Company-Id", first).header("Authorized-Company-Ids", first)
                .header("User-Id", "employee-42").header("Process-Id", process)
                .get(path).then().statusCode(400).body("code", equalTo("MISSING_COMPANY_ID"));
    }

    @Test
    void rejectsUnknownJsonFieldsAndInvalidDtos() {
        var first = "00000000-0000-0000-0000-000000000001";
        var path = "/api/v1/test-contexts/validate";
        for (var body : java.util.List.of("{\"name\":\"valid\",\"extra\":true}", "{\"name\":\"\"}")) {
            given().header("Company-Id", first).header("Authorized-Company-Ids", first).header("User-Id", "123")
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
