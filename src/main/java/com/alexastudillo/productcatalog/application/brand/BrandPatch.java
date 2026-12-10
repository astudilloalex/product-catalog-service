package com.alexastudillo.productcatalog.application.brand;
import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.domain.brand.BrandDetails;

public record BrandPatch(PatchField<String> code,PatchField<String> name,PatchField<String> description,
                         PatchField<String> logoReference,PatchField<String> websiteUrl) {
    public BrandDetails apply(BrandDetails existing) {
        return new BrandDetails(code.orElse(existing.code()),name.orElse(existing.name()),description.orElse(existing.description()),
                logoReference.orElse(existing.logoReference()),websiteUrl.orElse(existing.websiteUrl()));
    }
}
