package com.alexastudillo.productcatalog.application.outbox;

import com.alexastudillo.productcatalog.application.Clock;
import com.alexastudillo.productcatalog.application.TransactionPort;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import java.time.Duration;

public class OutboxDispatcher {
    public record Settings(int batch, Duration lease, RetryPolicy retry) {}
    public interface Metrics {
        void attempted();
        void failed();
        void published();
    }

    private final TransactionPort transactions;
    private final OutboxStore store;
    private final EventPublisher publisher;
    private final Clock clock;
    private final Settings settings;
    private final Metrics metrics;

    public OutboxDispatcher(TransactionPort transactions, OutboxStore store, EventPublisher publisher,
                            Clock clock, Settings settings, Metrics metrics) {
        this.transactions = transactions;
        this.store = store;
        this.publisher = publisher;
        this.clock = clock;
        this.settings = settings;
        this.metrics = metrics;
    }

    public Uni<Void> poll() {
        var now = clock.now();
        return transactions.write(() -> store.claim(now, now.plus(settings.lease()), settings.batch(), settings.retry().maxAttempts()))
                .chain(claims -> Multi.createFrom().iterable(claims).onItem().transformToUniAndConcatenate(this::send)
                        .collect().asList().replaceWithVoid());
    }

    private Uni<Boolean> send(ClaimedEvent event) {
        metrics.attempted();
        return publisher.publish(event).replaceWith(true).onFailure().recoverWithItem(false)
                .chain(confirmed -> confirmed ? onSuccess(event) : onFailure(event));
    }

    private Uni<Boolean> onSuccess(ClaimedEvent event) {
        return transactions.write(() -> store.published(event, clock.now()))
                .invoke(updated -> { if (updated) metrics.published(); });
    }

    private Uni<Boolean> onFailure(ClaimedEvent event) {
        metrics.failed();
        var now = clock.now();
        var next = settings.retry().exhausted(event.attempt()) ? null : now.plus(settings.retry().delay(event.attempt()));
        return transactions.write(() -> store.failed(event, now, next));
    }
}
