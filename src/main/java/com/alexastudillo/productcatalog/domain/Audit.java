package com.alexastudillo.productcatalog.domain;

import java.time.Instant;
import java.util.Objects;

public record Audit(Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {
    public Audit {
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(updatedAt);
        createdAt = createdAt.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        updatedAt = updatedAt.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        validateActor(createdBy);
        validateActor(updatedBy);
        if (updatedAt.isBefore(createdAt)) throw DomainViolation.invalid("INVALID_AUDIT_TIME");
    }
    public static Audit create(String actor, Instant now) { return new Audit(now, actor, now, actor); }
    public Audit update(String actor, Instant now) { return new Audit(createdAt, createdBy, now, actor); }
    private static void validateActor(String actor) {
        if (actor == null || actor.isBlank() || actor.length() > 255) throw DomainViolation.invalid("INVALID_USER_ID");
    }
}
