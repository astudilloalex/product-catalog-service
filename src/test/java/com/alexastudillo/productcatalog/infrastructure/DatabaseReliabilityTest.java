package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.CatalogException;
import io.vertx.pgclient.PgException;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseReliabilityTest {
    @Test void databaseFailuresUseSqlStateAndNeverExposeMessages() {
        assertFailure("23505",CatalogException.Kind.CONFLICT,"DATA_CONFLICT");
        assertFailure("23514",CatalogException.Kind.INVALID,"INVALID_DATA");
        assertFailure("55P03",CatalogException.Kind.UNAVAILABLE,"DATABASE_TIMEOUT");
        assertFailure("57014",CatalogException.Kind.UNAVAILABLE,"DATABASE_TIMEOUT");
        assertFailure("08007",CatalogException.Kind.UNAVAILABLE,"DATABASE_UNAVAILABLE");
        assertFailure("40P01",CatalogException.Kind.UNAVAILABLE,"DATABASE_RETRYABLE");
        var unknown=new PgException("secret SQL","ERROR","XX000","private detail");
        assertSame(unknown,SqlFailures.translate(unknown));
    }
    @Test void timeoutsMustBePositiveOrderedAndBounded() {
        assertDoesNotThrow(()->new DatabaseTimeoutPolicy(Duration.ofSeconds(1),Duration.ofSeconds(5),Duration.ofSeconds(10)));
        assertThrows(IllegalArgumentException.class,()->new DatabaseTimeoutPolicy(Duration.ZERO,Duration.ofSeconds(5),Duration.ofSeconds(10)));
        assertThrows(IllegalArgumentException.class,()->new DatabaseTimeoutPolicy(Duration.ofSeconds(5),Duration.ofSeconds(1),Duration.ofSeconds(10)));
        assertThrows(IllegalArgumentException.class,()->new DatabaseTimeoutPolicy(Duration.ofSeconds(1),Duration.ofSeconds(5),Duration.ofHours(1)));
    }
    private void assertFailure(String state,CatalogException.Kind kind,String code) {
        var translated=assertInstanceOf(CatalogException.class,SqlFailures.translate(new PgException("secret SQL","ERROR",state,"private detail")));
        assertEquals(kind,translated.kind());assertEquals(code,translated.code());assertEquals(code,translated.getMessage());
    }
}
