package com.alexastudillo.productcatalog.application.outbox;
import io.smallrye.mutiny.Uni;

/** Invoked in the same reactive transaction as an effective business mutation. */
public interface OutboxPort {
    Uni<Void> emit(EventChange change);
}
