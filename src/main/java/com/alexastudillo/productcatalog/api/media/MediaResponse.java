package com.alexastudillo.productcatalog.api.media;

import com.alexastudillo.productcatalog.domain.media.CatalogMedia;
import java.time.Instant;
import java.util.UUID;

public record MediaResponse(UUID id,UUID companyId,UUID itemId,UUID variantId,String mediaReference,String altText,int sortOrder,
                            Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static MediaResponse from(CatalogMedia value) {
        var d=value.details();var a=value.audit();
        return new MediaResponse(value.id(),value.company().value(),value.itemId(),value.variantId(),d.mediaReference(),d.altText(),d.sortOrder(),
                a.createdAt(),a.createdBy(),a.updatedAt(),a.updatedBy());
    }
}
