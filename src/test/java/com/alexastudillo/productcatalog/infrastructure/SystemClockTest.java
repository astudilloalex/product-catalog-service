package com.alexastudillo.productcatalog.infrastructure;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SystemClockTest {
    @Test
    void returnsCurrentInstant() {
        var before = Instant.now();
        var actual = new SystemClock().now();
        var after = Instant.now();
        assertFalse(actual.isBefore(before));
        assertFalse(actual.isAfter(after));
    }
}
