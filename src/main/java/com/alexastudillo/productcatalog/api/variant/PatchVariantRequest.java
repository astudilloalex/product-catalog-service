package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.variant.VariantPatch;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;

public class PatchVariantRequest {
    private PatchField<String> sku=PatchField.omitted(),name=PatchField.omitted(),unitOfMeasureCode=PatchField.omitted(),
            contentUnitOfMeasureCode=PatchField.omitted();
    private PatchField<BigDecimal> contentQuantity=PatchField.omitted();
    @JsonSetter public void setSku(String value) { sku=PatchField.of(value); }
    @JsonSetter public void setName(String value) { name=PatchField.of(value); }
    @JsonSetter public void setUnitOfMeasureCode(String value) { unitOfMeasureCode=PatchField.of(value); }
    @JsonSetter public void setContentUnitOfMeasureCode(String value) { contentUnitOfMeasureCode=PatchField.of(value); }
    @JsonSetter public void setContentQuantity(JsonNode value) { contentQuantity=PatchField.of(QuantityInput.parse(value)); }
    VariantPatch toCommand() { return new VariantPatch(sku,name,unitOfMeasureCode,contentQuantity,contentUnitOfMeasureCode); }
}
