package com.alexastudillo.productcatalog.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Immutable creation audit shared by all four association tables. */
public record CreationAudit(Instant createdAt,String createdBy) {
    public CreationAudit {
        createdAt=Objects.requireNonNull(createdAt).truncatedTo(ChronoUnit.MICROS);
        if(createdBy==null || createdBy.isBlank() || createdBy.length()>255) throw DomainViolation.invalid("INVALID_USER_ID");
    }
}
