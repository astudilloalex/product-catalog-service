package com.alexastudillo.productcatalog.application.outbox;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class OutboxPolicyTest {
    @Test void exponentialBackoffIsCapped() {
        var retry = new RetryPolicy(Duration.ofSeconds(2), Duration.ofSeconds(10), 4);
        assertEquals(Duration.ofSeconds(2), retry.delay(1));
        assertEquals(Duration.ofSeconds(4), retry.delay(2));
        assertEquals(Duration.ofSeconds(8), retry.delay(3));
        assertEquals(Duration.ofSeconds(10), retry.delay(100));
        assertFalse(retry.exhausted(3));
        assertTrue(retry.exhausted(4));
    }

    @Test void eventNamesAreVersionedAndStable() {
        assertEquals("catalog.item.created.v1", EventType.ITEM_CREATED.wireName());
        assertEquals("catalog.variant.attribute-values-changed.v1", EventType.VARIANT_ATTRIBUTE_VALUES_CHANGED.wireName());
    }

    @Test void modesSeparatePersistenceAndPublication() {
        assertFalse(OutboxMode.DISABLED.stores());
        assertTrue(OutboxMode.STORED_ONLY.stores());
        assertFalse(OutboxMode.STORED_ONLY.publishes());
        assertTrue(OutboxMode.PUBLISHED.publishes());
    }
}
