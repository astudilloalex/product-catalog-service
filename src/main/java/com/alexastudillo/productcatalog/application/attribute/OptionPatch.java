package com.alexastudillo.productcatalog.application.attribute;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.attribute.OptionDetails;

public record OptionPatch(PatchField<String> code,PatchField<String> label,PatchField<String> description,PatchField<Integer> sortOrder) {
    public OptionDetails apply(OptionDetails existing) {
        var order=sortOrder.orElse(existing.sortOrder());
        if (order==null) throw CatalogException.invalid("INVALID_SORT_ORDER");
        return new OptionDetails(code.orElse(existing.code()),label.orElse(existing.label()),description.orElse(existing.description()),order);
    }
}
