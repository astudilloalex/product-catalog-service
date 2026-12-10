package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.domain.variant.VariantDetails;
import java.math.BigDecimal;

public record VariantPatch(PatchField<String> sku,PatchField<String> name,PatchField<String> unitOfMeasureCode,
                           PatchField<BigDecimal> contentQuantity,PatchField<String> contentUnitOfMeasureCode) {
    public VariantDetails apply(VariantDetails existing) {
        return new VariantDetails(sku.orElse(existing.sku()),name.orElse(existing.name()),unitOfMeasureCode.orElse(existing.unitOfMeasureCode()),
                contentQuantity.orElse(existing.contentQuantity()),contentUnitOfMeasureCode.orElse(existing.contentUnitOfMeasureCode()));
    }
}
