package com.alexastudillo.productcatalog.api.media;

import com.alexastudillo.productcatalog.domain.media.MediaDetails;
import jakarta.validation.constraints.NotBlank;

public record CreateMediaRequest(@NotBlank String itemId,@NotBlank String mediaReference,String altText,Integer sortOrder,String variantId) {
    MediaDetails toDomain() { return new MediaDetails(mediaReference,altText,sortOrder==null?0:sortOrder); }
}
