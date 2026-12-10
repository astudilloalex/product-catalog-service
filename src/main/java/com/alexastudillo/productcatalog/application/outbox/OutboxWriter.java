package com.alexastudillo.productcatalog.application.outbox;

import com.alexastudillo.productcatalog.application.*;
import io.smallrye.mutiny.Uni;

public class OutboxWriter implements OutboxPort {
    private final OutboxMode mode;
    private final OutboxStore store;
    private final UuidGenerator ids;
    private final Clock clock;
    private final RequestContext context;

    public OutboxWriter(OutboxMode mode, OutboxStore store, UuidGenerator ids, Clock clock, RequestContext context) {
        this.mode = mode;
        this.store = store;
        this.ids = ids;
        this.clock = clock;
        this.context = context;
    }
    @Override public Uni<Void> emit(EventChange change) {
        if (!mode.stores()) return Uni.createFrom().voidItem();
        return ids.next().chain(id -> store.insert(new OutboxEvent(id, context.companyId(), change, clock.now(),
                new OutboxEvent.Headers(context.actor(), context.processId()))));
    }
}
