package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.api.value.AttributeValueInput;
import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;

public record VariantValueBatchRequest(@NotNull @Size(max=1000) List<@Valid @NotNull Entry> values) {
    public record Entry(@NotBlank String attributeId,@JsonProperty(value="value",required=true) @Valid AttributeValueInput value) {}
    Map<UUID,AttributeValue> toCommand() {
        var result=new LinkedHashMap<UUID,AttributeValue>();
        for(var entry:values) {
            var id=ApiInputs.uuid(entry.attributeId(),"INVALID_ATTRIBUTE_ID");
            if(result.containsKey(id)) throw CatalogException.invalid("DUPLICATE_ATTRIBUTE_ID");
            result.put(id,entry.value()==null?null:entry.value().toDomain());
        }
        return result;
    }
}
