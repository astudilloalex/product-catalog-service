package com.alexastudillo.productcatalog.application.item;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.domain.item.ItemDetails;

public record ItemPatch(PatchField<String> code, PatchField<String> name, PatchField<String> description) {
    public ItemDetails apply(ItemDetails existing) {
        return new ItemDetails(code.orElse(existing.code()), name.orElse(existing.name()),
                description.orElse(existing.description()), existing.type());
    }
}
