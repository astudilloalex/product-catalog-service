package com.alexastudillo.productcatalog.domain.brand;

import java.time.Instant;
import com.alexastudillo.productcatalog.domain.CreationAudit;
import java.util.Objects;
import java.util.UUID;

public record ItemBrandLink(UUID brandId, Instant createdAt, String createdBy) {
    public ItemBrandLink {
        Objects.requireNonNull(brandId);
        var audit=new CreationAudit(createdAt,createdBy);
        createdAt=audit.createdAt();createdBy=audit.createdBy();
    }
}
