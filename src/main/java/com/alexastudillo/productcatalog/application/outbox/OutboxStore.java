package com.alexastudillo.productcatalog.application.outbox;
import io.smallrye.mutiny.Uni;
import java.time.Instant;
import java.util.List;

public interface OutboxStore {
    Uni<Void> insert(OutboxEvent event);
    Uni<List<ClaimedEvent>> claim(Instant now, Instant leaseUntil, int batch, int maxAttempts);
    Uni<Boolean> published(ClaimedEvent claim, Instant now);
    Uni<Boolean> failed(ClaimedEvent claim, Instant now, Instant nextAttempt);
}
