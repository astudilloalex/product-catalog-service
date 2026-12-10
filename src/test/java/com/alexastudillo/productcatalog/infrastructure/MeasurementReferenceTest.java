package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.CatalogException;
import io.smallrye.mutiny.Uni;
import org.jboss.resteasy.reactive.RestResponse;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class MeasurementReferenceTest {
    private static final Duration WAIT = Duration.ofSeconds(1);

    @Test
    void validatesProviderUnitAndDimension() {
        var adapter = adapter(200, new MeasurementClient.UnitDto("KG", "MASS", true));
        assertEquals("MASS", adapter.requireActiveUnit("KG").await().atMost(WAIT).dimension());
        assertEquals("UNSUPPORTED_UNIT_DIMENSION", assertThrows(CatalogException.class,
                () -> adapter.requireDimension("KG", "COUNT").await().atMost(WAIT)).code());
    }

    @Test
    void rejectsUnknownInactiveAndMalformedUnit() {
        assertCode(adapter(404, null), "UNKNOWN_UNIT");
        assertCode(adapter(200, new MeasurementClient.UnitDto("KG", "MASS", false)), "INACTIVE_UNIT");
        assertCode(adapter(200, new MeasurementClient.UnitDto("G", "MASS", true)), "INVALID_MEASUREMENT_RESPONSE");
    }

    @Test
    void failsClosedWhenProviderUnavailable() {
        var adapter = new RemoteMeasurementReference(code -> Uni.createFrom().failure(new java.util.concurrent.TimeoutException()));
        assertCode(adapter, "MEASUREMENT_UNAVAILABLE");
        assertCode(adapter(503, null), "MEASUREMENT_UNAVAILABLE");
    }

    private RemoteMeasurementReference adapter(int status, MeasurementClient.UnitDto dto) {
        return new RemoteMeasurementReference(code -> Uni.createFrom().item(RestResponse.status(jakarta.ws.rs.core.Response.Status.fromStatusCode(status), dto)));
    }
    private void assertCode(RemoteMeasurementReference adapter, String expected) {
        assertEquals(expected, assertThrows(CatalogException.class,
                () -> adapter.requireActiveUnit("KG").await().atMost(WAIT)).code());
    }
}
