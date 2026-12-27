package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.infrastructure.health.CatalogDatabaseReadiness;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.InjectMock;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@QuarkusTest
@TestProfile(MeasurementWireTest.DatabaseFree.class)
@QuarkusTestResource(value = MeasurementWireTest.Provider.class, restrictToAnnotatedClass = true)
class MeasurementWireTest {
    private static final String PROCESS = "01234567-89ab-4cde-8abc-0123456789ab";
    @Inject MeasurementReferencePort measurement;
    @InjectMock RequestContext context;

    @BeforeEach void requestContext() {
        when(context.actor()).thenReturn("test-actor");
        when(context.processId()).thenReturn(UUID.fromString(PROCESS));
    }

    @Test void resolvesCoreAliasWithTheOriginalRequestContext() {
        var result = measurement.requireActiveUnit("KG").await().atMost(Duration.ofSeconds(5));
        assertEquals(new MeasurementReferencePort.UnitReference("KG", "MASS"), result);
    }

    @Test void readsUnknownUnitsFromAnHttpErrorBody() {
        var failure = assertThrows(CatalogException.class,
                () -> measurement.requireActiveUnit("G").await().atMost(Duration.ofSeconds(5)));
        assertEquals("UNKNOWN_UNIT", failure.code());
    }

    public static class DatabaseFree implements QuarkusTestProfile {
        @Override public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.hibernate-orm.active", "false",
                    "quarkus.arc.exclude-types", CatalogDatabaseReadiness.class.getName());
        }
    }

    public static class Provider implements QuarkusTestResourceLifecycleManager {
        private HttpServer server;

        @Override public Map<String, String> start() {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                server.createContext("/api/v1/measurement-units/resolve", this::resolve);
                server.start();
                return Map.of("quarkus.rest-client.measurement.url", "http://127.0.0.1:" + server.getAddress().getPort());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        private void resolve(HttpExchange exchange) throws IOException {
            try (exchange) {
                var params = Objects.toString(exchange.getRequestURI().getRawQuery(), "").split("&");
                Arrays.sort(params);
                boolean unknown = Arrays.equals(params, new String[]{"code=G", "system=CORE"});
                boolean known = Arrays.equals(params, new String[]{"code=KG", "system=CORE"});
                if (!matches(exchange) || !(unknown || known)) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                var json = unknown ? "{\"status\":404,\"code\":\"UNKNOWN_UNIT\"}" : """
                        {"status":200,"code":"MEASUREMENT_UNIT_RESOLVED","data":{
                          "identifier":{"system":"CORE","code":"KG"},"preferredCoreCode":"KGM",
                          "quantityKind":"MASS","name":"kilogram","symbol":"kg","active":true,"conversionAvailable":true}}
                        """;
                var body = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.getResponseHeaders().add("Process-Id", PROCESS);
                exchange.sendResponseHeaders(unknown ? 404 : 200, body.length);
                exchange.getResponseBody().write(body);
            }
        }

        private boolean matches(HttpExchange exchange) {
            var headers = exchange.getRequestHeaders();
            if (!"GET".equals(exchange.getRequestMethod())) return false;
            if (!List.of(PROCESS).equals(headers.get("Process-Id"))) return false;
            if (!List.of("test-actor").equals(headers.get("User-Id"))) return false;
            return List.of("Company-Id", "Authorized-Company-Ids", "Tenant-Id").stream().noneMatch(headers::containsKey);
        }

        @Override public void stop() {
            if (server != null) server.stop(0);
        }
    }
}
