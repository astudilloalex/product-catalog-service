package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;

final class QuantityInput {
    private QuantityInput() {}
    static BigDecimal parse(JsonNode value) {
        if (value==null || value.isNull()) return null;
        if (!value.isNumber()) throw CatalogException.invalid("INVALID_CONTENT_QUANTITY");
        return value.decimalValue();
    }
}
