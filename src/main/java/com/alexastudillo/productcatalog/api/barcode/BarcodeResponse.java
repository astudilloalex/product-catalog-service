package com.alexastudillo.productcatalog.api.barcode;

import com.alexastudillo.productcatalog.domain.barcode.*;
import java.time.Instant;
import java.util.UUID;

public record BarcodeResponse(UUID id,UUID companyId,UUID itemId,UUID variantId,String barcode,BarcodeType barcodeType,
                              boolean isActive,Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static BarcodeResponse from(UUID itemId,CatalogBarcode value) {
        var audit=value.audit();
        return new BarcodeResponse(value.id(),value.company().value(),itemId,value.variantId(),value.identity().barcode(),
                value.identity().type(),value.active(),audit.createdAt(),audit.createdBy(),audit.updatedAt(),audit.updatedBy());
    }
}
