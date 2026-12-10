package com.alexastudillo.productcatalog.application.outbox;

import com.alexastudillo.productcatalog.application.TransactionPort;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import static org.mockito.Mockito.*;

class OutboxDispatcherTest {
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final OutboxStore store = mock(OutboxStore.class);
    private final EventPublisher publisher = mock(EventPublisher.class);
    private final OutboxDispatcher.Metrics metrics = mock(OutboxDispatcher.Metrics.class);
    private final OutboxDispatcher.Settings settings = new OutboxDispatcher.Settings(2, Duration.ofMinutes(1),
            new RetryPolicy(Duration.ofSeconds(2), Duration.ofSeconds(10), 3));
    private boolean inTransaction;
    private final TransactionPort transactions = new TransactionPort() {
        public <T> Uni<T> write(Supplier<Uni<T>> operation) {
            inTransaction = true;
            return operation.get().eventually(() -> inTransaction = false);
        }
        public <T> Uni<T> read(Supplier<Uni<T>> operation) { return operation.get(); }
    };

    @Test void confirmsOutsideTransactionAndRetriesFailedDeliveries() {
        var success = new ClaimedEvent(new UUID(0, 1), "catalog.item.created.v1", "{}", 1, "lease");
        var failure = new ClaimedEvent(new UUID(0, 2), "catalog.item.updated.v1", "{}", 3, "lease");
        when(store.claim(now, now.plus(Duration.ofMinutes(1)), 2, 3)).thenReturn(Uni.createFrom().item(List.of(success, failure)));
        when(publisher.publish(success)).thenAnswer(call -> {
            org.junit.jupiter.api.Assertions.assertFalse(inTransaction);
            return Uni.createFrom().voidItem();
        });
        when(publisher.publish(failure)).thenReturn(Uni.createFrom().failure(new RuntimeException("NACK")));
        when(store.published(success, now)).thenReturn(Uni.createFrom().item(true));
        when(store.failed(failure, now, null)).thenReturn(Uni.createFrom().item(true));
        new OutboxDispatcher(transactions, store, publisher, () -> now, settings, metrics).poll().await().atMost(Duration.ofSeconds(1));
        verify(store).published(success, now);
        verify(store).failed(failure, now, null);
        verify(metrics, times(2)).attempted();
        verify(metrics).failed();
    }
}
