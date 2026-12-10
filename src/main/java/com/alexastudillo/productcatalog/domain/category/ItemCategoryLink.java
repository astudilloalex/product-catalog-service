package com.alexastudillo.productcatalog.domain.category;

import java.time.Instant;
import com.alexastudillo.productcatalog.domain.CreationAudit;
import java.util.Objects;
import java.util.UUID;

public record ItemCategoryLink(UUID categoryId, Instant createdAt, String createdBy) {
    public ItemCategoryLink {
        Objects.requireNonNull(categoryId);
        var audit=new CreationAudit(createdAt,createdBy);
        createdAt=audit.createdAt();createdBy=audit.createdBy();
    }
}
