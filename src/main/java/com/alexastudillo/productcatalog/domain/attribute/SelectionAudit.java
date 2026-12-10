package com.alexastudillo.productcatalog.domain.attribute;
import java.time.Instant;
import com.alexastudillo.productcatalog.domain.CreationAudit;
import java.util.Objects;
import java.util.UUID;

public record SelectionAudit(UUID optionId,Instant createdAt,String createdBy) {
    public SelectionAudit {
        Objects.requireNonNull(optionId);
        var audit=new CreationAudit(createdAt,createdBy);
        createdAt=audit.createdAt();createdBy=audit.createdBy();
    }
}
