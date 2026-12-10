package com.alexastudillo.productcatalog.api.category;

import com.alexastudillo.productcatalog.domain.category.CatalogCategory;
import java.time.Instant;
import java.util.UUID;

public record CategoryResponse(UUID id,UUID companyId,UUID parentId,String code,String name,String description,
                               boolean isActive,int sortOrder,Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    public static CategoryResponse from(CatalogCategory category) {
        var details=category.details();
        var audit=category.audit();
        return new CategoryResponse(category.id(),category.company().value(),details.parentId(),details.code(),details.name(),
                details.description(),category.active(),details.sortOrder(),audit.createdAt(),audit.createdBy(),audit.updatedAt(),audit.updatedBy());
    }
}
