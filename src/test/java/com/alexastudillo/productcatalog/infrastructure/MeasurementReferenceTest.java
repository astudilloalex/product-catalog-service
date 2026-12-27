package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MeasurementReferenceTest {
    private static final Duration WAIT = Duration.ofSeconds(1);
    private static final String PROCESS = "01234567-89ab-4cde-8abc-0123456789ab";
    private static final String RESOLVED = """
            {"status":200,"code":"MEASUREMENT_UNIT_RESOLVED","data":{
              "identifier":{"system":"CORE","code":"KG"},"preferredCoreCode":"KGM",
              "name":"kilogram","quantityKind":"MASS","active":true,"conversionAvailable":false}}
            """;
    private static final String UNKNOWN = """
            {"status":404,"code":"UNKNOWN_UNIT"}
            """;
    private final RequestContext context = mock(RequestContext.class);
    private final ObjectMapper mapper = new ObjectMapper();

    MeasurementReferenceTest() {
        when(context.actor()).thenReturn("test-actor");
        when(context.processId()).thenReturn(UUID.fromString(PROCESS));
    }

    @Test void preservesAliasAndValidatesQuantityKindEvenWithoutConversion() {
        var adapter = adapter(200, RESOLVED);
        assertEquals(new MeasurementReferencePort.UnitReference("KG", "MASS"),
                adapter.requireActiveUnit(" KG ").await().atMost(WAIT));
        assertEquals("UNSUPPORTED_UNIT_DIMENSION", assertThrows(CatalogException.class,
                () -> adapter.requireDimension("KG", "COUNT").await().atMost(WAIT)).code());
    }

    @Test void rejectsUnknownAndInactiveUnits() {
        assertCode(adapter(404, UNKNOWN), "UNKNOWN_UNIT");
        assertCode(adapter(200, RESOLVED.replace("\"active\":true", "\"active\":false")), "INACTIVE_UNIT");
    }

    @Test void distinguishesMissingRoutesFromUnknownUnits() {
        assertCode(adapter(404, null), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(404, "<html>Not Found</html>"), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(404, UNKNOWN.replace("UNKNOWN_UNIT", "NOT_FOUND")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(404, UNKNOWN.replace("404", "400")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(400, UNKNOWN), "INVALID_MEASUREMENT_RESPONSE");
    }

    @Test void rejectsUncorrelatedResponses() {
        assertCode(adapter(200, RESOLVED, null), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(404, UNKNOWN, "other-process"), "INVALID_MEASUREMENT_RESPONSE");
    }

    @Test void rejectsMalformedOrMismatchedSuccess() {
        assertCode(adapter(200, null), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, " "), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, "{}"), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("true", "false,\"active\":true")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED + "{}"), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("200", "201")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("MEASUREMENT_UNIT_RESOLVED", "OK")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("CORE", "UCUM")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("\"KG\"", "\"KGM\"")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("MASS", " ")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("true", "\"true\"")), "INVALID_MEASUREMENT_RESPONSE");
        assertCode(adapter(200, RESOLVED.replace("active", "enabled")), "INVALID_MEASUREMENT_RESPONSE");
    }

    @Test void failsClosedWhenProviderUnavailable() {
        MeasurementClient timeout = (system, code, process, user) -> Uni.createFrom().failure(new TimeoutException());
        assertCode(new RemoteMeasurementReference(timeout, context, mapper), "MEASUREMENT_UNAVAILABLE");
        assertCode(adapter(503, "Service unavailable"), "MEASUREMENT_UNAVAILABLE");
    }

    @Test void forwardsTheActorAtTheProviderLimitWithoutTruncatingIt() {
        var actor = "x".repeat(127) + Character.toString(0x1F600);
        when(context.actor()).thenReturn(actor);
        var client = mock(MeasurementClient.class);
        when(client.resolve("CORE", "KG", PROCESS, actor)).thenReturn(response(200, RESOLVED, PROCESS));
        var adapter = new RemoteMeasurementReference(client, context, mapper);
        assertEquals("KG", adapter.requireActiveUnit("KG").await().atMost(WAIT).code());
        when(context.actor()).thenReturn(actor + "x");
        assertCode(adapter, "INVALID_USER_ID");
        when(context.actor()).thenReturn("a,b");
        assertCode(adapter, "INVALID_USER_ID");
        verify(client).resolve("CORE", "KG", PROCESS, actor);
        verifyNoMoreInteractions(client);
    }

    @ParameterizedTest
    @ValueSource(strings = {"A B", "U/S", "-KG", ".EA", "中文"})
    void rejectsInvalidCoreCodesBeforeCallingProvider(String code) {
        var client = mock(MeasurementClient.class);
        var adapter = new RemoteMeasurementReference(client, context, mapper);
        assertEquals("INVALID_UNIT_CODE", assertThrows(CatalogException.class,
                () -> adapter.requireActiveUnit(code).await().atMost(WAIT)).code());
        verifyNoInteractions(client);
    }

    private RemoteMeasurementReference adapter(int status, String json) {
        return adapter(status, json, PROCESS);
    }

    private RemoteMeasurementReference adapter(int status, String json, String id) {
        return new RemoteMeasurementReference((system, code, process, user) -> response(status, json, id), context, mapper);
    }

    private Uni<Response> response(int status, String json, String id) {
        var builder = Response.status(status).entity(json);
        if (id != null) builder.header("Process-Id", id);
        return Uni.createFrom().item(builder.build());
    }

    private void assertCode(RemoteMeasurementReference adapter, String expected) {
        var failure = assertThrows(CatalogException.class, () -> adapter.requireActiveUnit("KG").await().atMost(WAIT));
        assertEquals(expected, failure.code());
        assertEquals(switch (expected) {
            case "INVALID_MEASUREMENT_RESPONSE" -> CatalogException.Kind.BAD_DEPENDENCY;
            case "MEASUREMENT_UNAVAILABLE" -> CatalogException.Kind.UNAVAILABLE;
            default -> CatalogException.Kind.INVALID;
        }, failure.kind());
    }
}
