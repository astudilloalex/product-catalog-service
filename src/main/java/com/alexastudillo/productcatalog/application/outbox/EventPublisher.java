package com.alexastudillo.productcatalog.application.outbox;
import io.smallrye.mutiny.Uni;

public interface EventPublisher {
    /** Completes only on broker confirmation of a routed persistent message. */
    Uni<Void> publish(ClaimedEvent event);
}
