package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.TransactionPort;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(StoredOnlyOutboxTest.Profile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class, restrictToAnnotatedClass=true)
class StoredOnlyOutboxTest {
    public static class Profile extends InfrastructureProfile {
        @Override public Map<String,String> getConfigOverrides() {
            return Map.of("product-catalog.outbox.mode", "stored-only", "product-catalog.outbox.poll-interval", "1s");
        }
    }
    @Inject OutboxStore store;
    @Inject TransactionPort transactions;

    @Test @RunOnVertxContext
    void startsAndStoresWithoutAnyBroker(UniAsserter asserter) {
        var now = Instant.now();
        var id = UUID.fromString("01900000-0000-7000-8000-000000000001");
        var change = new EventChange(id, "ITEM", EventType.ITEM_CREATED, Map.of("name","Item"));
        var event = new OutboxEvent(id, new CompanyId(new UUID(0,1)), change, now,
                new OutboxEvent.Headers("operator", new UUID(0,2)));
        asserter.execute(() -> transactions.write(() -> store.insert(event)));
        asserter.assertThat(() -> transactions.write(() -> store.claim(now.plusSeconds(1), now.plusSeconds(30), 1, 3)),
                claims -> assertEquals(id, claims.getFirst().id()));
    }
}
