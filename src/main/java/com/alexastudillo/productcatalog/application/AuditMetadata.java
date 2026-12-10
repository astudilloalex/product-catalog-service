package com.alexastudillo.productcatalog.application;

import java.time.Instant;
import java.util.Objects;

public record AuditMetadata(Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {
    public AuditMetadata {
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(updatedAt);
        validateActor(createdBy);
        validateActor(updatedBy);
        if (updatedAt.isBefore(createdAt)) throw CatalogException.invalid("INVALID_AUDIT_TIME");
    }
    public static AuditMetadata create(Clock clock, RequestContext context) {
        var now = clock.now();
        return new AuditMetadata(now, context.actor(), now, context.actor());
    }
    public AuditMetadata update(Clock clock, RequestContext context) {
        return new AuditMetadata(createdAt, createdBy, clock.now(), context.actor());
    }
    private static void validateActor(String actor) {
        if (actor == null || actor.isBlank() || actor.length() > 255) throw CatalogException.invalid("INVALID_USER_ID");
    }
}
