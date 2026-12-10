package com.alexastudillo.productcatalog.application.outbox;
import com.alexastudillo.productcatalog.domain.CompanyId;
import java.time.Instant;
import java.util.UUID;

public record OutboxEvent(UUID id, CompanyId company, EventChange change, Instant occurredAt, Headers headers) {
    public record Headers(String actorId, UUID processId) {}
}
