package com.alexastudillo.productcatalog.application;

import java.time.Instant;

public record AuditMetadata(Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {
    public AuditMetadata {
        try {
            var audit=new com.alexastudillo.productcatalog.domain.Audit(createdAt,createdBy,updatedAt,updatedBy);
            createdAt=audit.createdAt();createdBy=audit.createdBy();updatedAt=audit.updatedAt();updatedBy=audit.updatedBy();
        } catch (com.alexastudillo.productcatalog.domain.DomainViolation error) {
            throw CatalogException.invalid(error.code());
        }
    }
    public static AuditMetadata create(Clock clock, RequestContext context) {
        var now = clock.now();
        return new AuditMetadata(now, context.actor(), now, context.actor());
    }
    public AuditMetadata update(Clock clock, RequestContext context) {
        return new AuditMetadata(createdAt, createdBy, clock.now(), context.actor());
    }
}
