package com.alexastudillo.productcatalog.domain.category;

import com.alexastudillo.productcatalog.domain.*;
import java.util.UUID;

public record CategoryDetails(String code, String name, String description, UUID parentId, int sortOrder) {
    public CategoryDetails {
        code = CatalogText.required(code,64,"INVALID_CODE");
        name = CatalogText.required(name,150,"INVALID_NAME");
        if (sortOrder < 0) throw DomainViolation.invalid("INVALID_SORT_ORDER");
    }
}
