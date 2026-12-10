package com.alexastudillo.productcatalog.application.media;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.media.MediaDetails;

public record MediaPatch(PatchField<String> mediaReference,PatchField<String> altText,PatchField<Integer> sortOrder) {
    public MediaDetails apply(MediaDetails existing) {
        var order=sortOrder.orElse(existing.sortOrder());
        if(order==null) throw CatalogException.invalid("INVALID_SORT_ORDER");
        return new MediaDetails(mediaReference.orElse(existing.mediaReference()),altText.orElse(existing.altText()),order);
    }
}
