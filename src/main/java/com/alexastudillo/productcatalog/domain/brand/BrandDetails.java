package com.alexastudillo.productcatalog.domain.brand;

import com.alexastudillo.productcatalog.domain.*;
import java.net.URI;

public record BrandDetails(String code,String name,String description,String logoReference,String websiteUrl) {
    public BrandDetails {
        code=CatalogText.required(code,64,"INVALID_CODE");
        name=CatalogText.required(name,150,"INVALID_NAME");
        if (logoReference!=null && logoReference.isBlank()) throw DomainViolation.invalid("INVALID_LOGO_REFERENCE");
        if (websiteUrl!=null) validateUrl(websiteUrl);
    }
    private static void validateUrl(String value) {
        if (value.length()>500) throw DomainViolation.invalid("INVALID_WEBSITE_URL");
        try {
            var uri=URI.create(value);
            if (uri.getHost()!=null && uri.getUserInfo()==null &&
                    ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) return;
        } catch (IllegalArgumentException ignored) { }
        throw DomainViolation.invalid("INVALID_WEBSITE_URL");
    }
}
