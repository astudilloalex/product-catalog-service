package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.api.value.AttributeValueInput;
import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.variant.CreateVariantCommand;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import com.alexastudillo.productcatalog.domain.variant.VariantDetails;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;

public record CreateVariantRequest(@NotBlank String itemId,@NotBlank String sku,String name,@NotBlank String unitOfMeasureCode,
                                   JsonNode contentQuantity,String contentUnitOfMeasureCode,
                                   @Size(max=1000) List<@Valid @NotNull AxisInput> axisValues) {
    public record AxisInput(@NotBlank String attributeId,@Valid @NotNull AttributeValueInput value) {}
    CreateVariantCommand toCommand() {
        var details=new VariantDetails(sku,name,unitOfMeasureCode,QuantityInput.parse(contentQuantity),contentUnitOfMeasureCode);
        var axes=new LinkedHashMap<UUID,AttributeValue>();
        if (axisValues!=null) for (var input:axisValues) {
            var id=ApiInputs.uuid(input.attributeId(),"INVALID_ATTRIBUTE_ID");
            if (axes.putIfAbsent(id,input.value().toDomain())!=null) throw CatalogException.invalid("DUPLICATE_AXIS_ATTRIBUTE");
        }
        return new CreateVariantCommand(details,axes);
    }
}
