package com.alexastudillo.productcatalog.domain.media;

import com.alexastudillo.productcatalog.domain.*;

public record MediaDetails(String mediaReference,String altText,int sortOrder) {
    public MediaDetails {
        mediaReference=CatalogText.required(mediaReference,2048,"INVALID_MEDIA_REFERENCE");
        if(mediaReference.codePoints().anyMatch(Character::isISOControl)) throw DomainViolation.invalid("INVALID_MEDIA_REFERENCE");
        if(altText!=null && altText.length()>255) throw DomainViolation.invalid("INVALID_ALT_TEXT");
        if(sortOrder<0) throw DomainViolation.invalid("INVALID_SORT_ORDER");
    }
}
