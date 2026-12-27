package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.RequestContext;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DevMeasurementFixtureTest {
    private final RequestContext context = mock(RequestContext.class);
    private final DevMeasurementFixture fixture = new DevMeasurementFixture(context);

    DevMeasurementFixtureTest() {
        when(context.actor()).thenReturn("test-actor");
        when(context.processId()).thenReturn(new UUID(0, 1));
    }

    @ParameterizedTest
    @CsvSource({
            "EA,COUNT", "KGM,MASS", "KG,MASS", "GRM,MASS", "LBR,MASS",
            "LTR,VOLUME", "MLT,VOLUME", "MTR,LENGTH", "KMT,LENGTH", "SMI,LENGTH",
            "SEC,TIME", "MIN,TIME", "HUR,TIME", "KEL,TEMPERATURE", "CEL,TEMPERATURE", "FAH,TEMPERATURE",
            "MTS,SPEED", "KMH,SPEED", "WTT,POWER", "KWT,POWER", "JOU,ENERGY", "KWH,ENERGY"
    })
    void mirrorsCoreIdentifiers(String code, String quantityKind) {
        var unit = fixture.requireActiveUnit(code).await().atMost(Duration.ofSeconds(1));
        assertEquals(code, unit.code());
        assertEquals(quantityKind, unit.dimension());
    }

    @ParameterizedTest
    @ValueSource(strings = {"G", "L", "ML", "M", "kg"})
    void rejectsNonCoreSpellings(String code) {
        var error = assertThrows(CatalogException.class,
                () -> fixture.requireActiveUnit(code).await().atMost(Duration.ofSeconds(1)));
        assertEquals("UNKNOWN_UNIT", error.code());
    }
}
