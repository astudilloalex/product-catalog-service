package com.alexastudillo.productcatalog.domain.item;

import com.alexastudillo.productcatalog.domain.*;

public record ItemDetails(String code, String name, String description, ItemType type) {
    public ItemDetails {
        code = CatalogText.required(code, 64, "INVALID_CODE");
        name = CatalogText.required(name, 200, "INVALID_NAME");
        if (type == null) throw DomainViolation.invalid("INVALID_ITEM_TYPE");
    }
}
