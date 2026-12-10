package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(InfrastructureProfile.class)
@QuarkusTestResource(value=IsolatedInfrastructure.class, restrictToAnnotatedClass=true)
class OutboxIntegrationTest {
    @Inject TransactionPort tx;
    @Inject UuidGenerator ids;
    @Inject OutboxStore store;
    @Inject EventPublisher publisher;
    @Inject io.vertx.mutiny.core.Vertx vertx;
    @Inject io.vertx.mutiny.pgclient.PgPool pool;
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @Test @RunOnVertxContext
    void expiredClaimCanBeRecoveredAndStaleClaimCannotFinalize(UniAsserter asserter) {
        var firstLease = now.plusSeconds(30);
        var secondNow = firstLease.plusSeconds(1);
        var secondLease = secondNow.plusSeconds(30);
        asserter.execute(() -> tx.write(this::insert));
        asserter.assertThat(() -> tx.write(() -> store.claim(now, firstLease, 1, 3)), first -> {
            assertEquals(1, first.size());
            assertEquals(1, first.getFirst().attempt());
            asserter.putData("first", first.getFirst());
        });
        asserter.assertThat(() -> tx.write(() -> store.claim(now, firstLease, 1, 3)), second -> assertTrue(second.isEmpty()));
        asserter.assertThat(() -> tx.write(() -> store.claim(secondNow, secondLease, 1, 3)), second -> {
            assertEquals(1, second.size());
            var event = second.getFirst();
            assertEquals(((ClaimedEvent) asserter.getData("first")).id(), event.id());
            assertEquals(2, event.attempt());
            assertTrue(event.body().contains("catalog.item.created.v1"));
            asserter.putData("second", event);
        });
        asserter.assertThat(() -> tx.write(() -> store.published((ClaimedEvent) asserter.getData("first"), secondNow)), assertFalseResult());
        asserter.assertThat(() -> tx.write(() -> store.published((ClaimedEvent) asserter.getData("second"), secondNow)), assertTrueResult());
    }

    @Test @RunOnVertxContext
    void rolledBackBusinessTransactionLeavesNoEvent(UniAsserter asserter) {
        asserter.assertFailedWith(() -> tx.write(() -> insert().chain(() -> Uni.createFrom().failure(new IllegalStateException("rollback")))),
                IllegalStateException.class);
        asserter.assertThat(() -> tx.write(() -> store.claim(now, now.plusSeconds(30), 100, 3)),
                claims -> assertTrue(claims.isEmpty()));
    }

    @Test @RunOnVertxContext
    void expiredExhaustedAttemptBecomesTerminal(UniAsserter asserter) {
        asserter.execute(() -> tx.write(this::insert));
        asserter.assertThat(() -> tx.write(() -> store.claim(now, now.plusSeconds(30), 1, 1)), claims -> {
            assertEquals(1, claims.size());
            asserter.putData("exhausted", claims.getFirst());
        });
        asserter.assertThat(() -> tx.write(() -> store.claim(now.plusSeconds(31), now.plusSeconds(60), 1, 1)),
                claims -> assertTrue(claims.isEmpty()));
        asserter.assertThat(() -> pool.query("select count(*) as total from outbox_events where status='FAILED' and next_attempt_at is null").execute(),
                rows -> assertEquals(1L, rows.iterator().next().getLong("total")));
    }

    @Test @RunOnVertxContext
    void skipsRowsLockedByAnotherWorker(UniAsserter asserter) {
        asserter.execute(() -> tx.write(this::insert));
        asserter.assertThat(() -> pool.withTransaction(connection ->
                connection.query("select id from outbox_events where status='PENDING' for update").execute()
                        .chain(() -> tx.write(() -> store.claim(now, now.plusSeconds(30), 100, 3)))),
                claims -> assertTrue(claims.isEmpty()));
        asserter.assertThat(() -> tx.write(() -> store.claim(now, now.plusSeconds(30), 100, 3)), claims -> {
            assertEquals(1, claims.size());
            asserter.putData("locked", claims.getFirst());
        });
        asserter.assertThat(() -> tx.write(() -> store.published((ClaimedEvent) asserter.getData("locked"), now)),
                result -> assertTrue(result));
    }

    @Test @RunOnVertxContext
    void brokerConfirmsRoutedMessagesAndRejectsUnroutable(UniAsserter asserter) {
        asserter.execute(() -> vertx.executeBlocking(() -> {
            var factory = new com.rabbitmq.client.ConnectionFactory();
            factory.setUri(IsolatedInfrastructure.rabbitUri());
            try (var connection = factory.newConnection(); var channel = connection.createChannel()) {
                channel.exchangeDeclare("product-catalog.events", "topic", true);
                channel.queueDeclare("catalog-test", true, false, false, null);
                channel.queueBind("catalog-test", "product-catalog.events", "catalog.#");
            }
            return null;
        }));
        var routed = new ClaimedEvent(new UUID(0, 1), "catalog.item.created.v1", "{}", 1, "lease");
        var unrouted = new ClaimedEvent(new UUID(0, 2), "not-routed", "{}", 1, "lease");
        asserter.execute(() -> publisher.publish(routed));
        asserter.assertFailedWith(() -> publisher.publish(unrouted), IllegalStateException.class);
    }

    private Uni<Void> insert() {
        return ids.next().chain(id -> store.insert(new OutboxEvent(id, new CompanyId(new UUID(0, 1)),
                new EventChange(new UUID(0, 2), "ITEM", EventType.ITEM_CREATED, Map.of("name", "Item")),
                now, new OutboxEvent.Headers("operator", new UUID(0, 3)))));
    }
    private java.util.function.Consumer<Boolean> assertTrueResult() { return result -> assertTrue(result); }
    private java.util.function.Consumer<Boolean> assertFalseResult() { return result -> assertFalse(result); }
}
