package com.alexastudillo.productcatalog.infrastructure.outbox;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import io.quarkus.scheduler.Scheduled;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

@ApplicationScoped
public class OutboxScheduler {
    private static final Logger LOG = Logger.getLogger(OutboxScheduler.class);
    @Inject OutboxSettings settings;
    @Inject TransactionPort transactions;
    @Inject OutboxStore store;
    @Inject EventPublisher publisher;
    @Inject Clock clock;
    @Inject OutboxMetrics metrics;

    @Scheduled(every="${product-catalog.outbox.poll-interval:5s}", concurrentExecution=Scheduled.ConcurrentExecution.SKIP)
    Uni<Void> poll() {
        if (!settings.mode().stores()) return Uni.createFrom().voidItem();
        var work = settings.mode().publishes() ? dispatcher().poll() : Uni.createFrom().voidItem();
        return work.chain(() -> transactions.read(metrics::refresh)).onFailure().recoverWithItem(error -> {
            LOG.warn("Outbox polling failed; committed events remain recoverable");
            return null;
        });
    }

    private OutboxDispatcher dispatcher() {
        var retry = new RetryPolicy(settings.initialBackoff(), settings.maxBackoff(), settings.maxAttempts());
        var config = new OutboxDispatcher.Settings(settings.batch(), settings.lease(), retry);
        return new OutboxDispatcher(transactions, store, publisher, clock, config, metrics);
    }
}
