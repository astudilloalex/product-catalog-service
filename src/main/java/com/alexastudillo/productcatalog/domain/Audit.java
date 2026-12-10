package com.alexastudillo.productcatalog.domain;

import java.time.Instant;

public record Audit(Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    public Audit {
        var created=new CreationAudit(createdAt,createdBy);
        var updated=new CreationAudit(updatedAt,updatedBy);
        createdAt=created.createdAt();createdBy=created.createdBy();
        updatedAt=updated.createdAt();updatedBy=updated.createdBy();
        if(updatedAt.isBefore(createdAt)) throw DomainViolation.invalid("INVALID_AUDIT_TIME");
    }
    public static Audit create(String actor,Instant now) { return new Audit(now,actor,now,actor); }
    public Audit update(String actor,Instant now) { return new Audit(createdAt,createdBy,now,actor); }
}
