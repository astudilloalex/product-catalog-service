package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.outbox.*;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(InfrastructureProfile.class)
@QuarkusTestResource(value=DatabaseOnlyInfrastructure.class, restrictToAnnotatedClass=true)
class DisabledOutboxTest {
    @Inject OutboxPort outbox;
    @Inject PgPool pool;

    @Test @RunOnVertxContext
    void startsWithoutBrokerAndDoesNotPersist(UniAsserter asserter) {
        var change = new EventChange(new UUID(0,1), "ITEM", EventType.ITEM_CREATED, Map.of("name", "Item"));
        asserter.execute(() -> outbox.emit(change));
        asserter.assertThat(() -> pool.query("select count(*) as total from outbox_events").execute(),
                rows -> assertEquals(0L, rows.iterator().next().getLong("total")));
    }
}
