package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.application.variant.VariantView;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public record VariantResponse(UUID id,UUID companyId,UUID itemId,String sku,String name,String unitOfMeasureCode,
                              BigDecimal contentQuantity,String contentUnitOfMeasureCode,CatalogStatus status,
                              List<UUID> brandIds,boolean effectiveAvailable,Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static VariantResponse from(VariantView view) {
        var value=view.variant();var d=value.details();var a=value.audit();
        return new VariantResponse(value.id(),value.company().value(),value.itemId(),d.sku(),d.name(),d.unitOfMeasureCode(),
                d.contentQuantity(),d.contentUnitOfMeasureCode(),value.status(),view.brandIds(),view.effectiveAvailable(),
                a.createdAt(),a.createdBy(),a.updatedAt(),a.updatedBy());
    }
}
