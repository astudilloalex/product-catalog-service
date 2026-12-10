package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import java.util.UUID;

public record VariantValueKey(CompanyId company,UUID itemId,UUID variantId) {
    public static VariantValueKey from(CatalogVariant value) { return new VariantValueKey(value.company(),value.itemId(),value.id()); }
}
