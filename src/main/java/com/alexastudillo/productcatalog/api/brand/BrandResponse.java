package com.alexastudillo.productcatalog.api.brand;

import com.alexastudillo.productcatalog.domain.brand.CatalogBrand;
import java.time.Instant;
import java.util.UUID;

public record BrandResponse(UUID id,UUID companyId,String code,String name,String description,String logoReference,String websiteUrl,
                            boolean isActive,Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static BrandResponse from(CatalogBrand brand) {
        var details=brand.details();var audit=brand.audit();
        return new BrandResponse(brand.id(),brand.company().value(),details.code(),details.name(),details.description(),
                details.logoReference(),details.websiteUrl(),brand.active(),audit.createdAt(),audit.createdBy(),audit.updatedAt(),audit.updatedBy());
    }
}
