package com.alexastudillo.productcatalog.application.category;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.category.CategoryDetails;
import java.util.UUID;

public record CategoryPatch(PatchField<String> code, PatchField<String> name, PatchField<String> description,
                            PatchField<UUID> parentId, PatchField<Integer> sortOrder) {
    public CategoryDetails apply(CategoryDetails existing) {
        var order = sortOrder.orElse(existing.sortOrder());
        if (order == null) throw CatalogException.invalid("INVALID_SORT_ORDER");
        return new CategoryDetails(code.orElse(existing.code()), name.orElse(existing.name()), description.orElse(existing.description()),
                parentId.orElse(existing.parentId()), order);
    }
}
