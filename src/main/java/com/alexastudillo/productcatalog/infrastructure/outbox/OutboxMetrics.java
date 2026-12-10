package com.alexastudillo.productcatalog.infrastructure.outbox;

import com.alexastudillo.productcatalog.application.outbox.OutboxDispatcher;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.annotation.PostConstruct;
import java.util.concurrent.atomic.AtomicLong;

@ApplicationScoped
public class OutboxMetrics implements OutboxDispatcher.Metrics {
    @Inject MeterRegistry registry;
    private final AtomicLong pending = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();
    private final AtomicLong published = new AtomicLong();
    private final AtomicLong oldestAge = new AtomicLong();

    @PostConstruct void register() {
        registry.gauge("catalog.outbox.pending", pending);
        registry.gauge("catalog.outbox.failed", failed);
        registry.gauge("catalog.outbox.published", published);
        registry.gauge("catalog.outbox.oldest.pending.age.seconds", oldestAge);
    }

    public void attempted() { registry.counter("catalog.outbox.publication.attempts").increment(); }
    public void failed() { registry.counter("catalog.outbox.publication.errors").increment(); }
    public void published() { registry.counter("catalog.outbox.publication.confirmed").increment(); }

    public Uni<Void> refresh() {
        return Panache.getSession().chain(session -> session.createNativeQuery("""
            select count(*) filter(where status='PENDING'),count(*) filter(where status='FAILED'),
              count(*) filter(where status='PUBLISHED'),
              coalesce(extract(epoch from now()-min(occurred_at) filter(where status='PENDING')),0)
            from outbox_events
            """, Object[].class).getSingleResult()).invoke(row -> {
                pending.set(((Number) row[0]).longValue());
                failed.set(((Number) row[1]).longValue());
                published.set(((Number) row[2]).longValue());
                oldestAge.set(Math.max(0, ((Number) row[3]).longValue()));
            }).replaceWithVoid();
    }
}
