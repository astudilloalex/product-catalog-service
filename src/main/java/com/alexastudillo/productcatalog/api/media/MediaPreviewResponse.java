package com.alexastudillo.productcatalog.api.media;

import com.alexastudillo.productcatalog.domain.media.CatalogMedia;
import java.util.UUID;

public record MediaPreviewResponse(UUID id,UUID variantId,String mediaReference,String altText,int sortOrder) {
    public static MediaPreviewResponse from(CatalogMedia value) {
        var d=value.details();
        return new MediaPreviewResponse(value.id(),value.variantId(),d.mediaReference(),d.altText(),d.sortOrder());
    }
}
