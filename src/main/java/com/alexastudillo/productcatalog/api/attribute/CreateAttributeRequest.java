package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.domain.attribute.*;
import jakarta.validation.constraints.*;

public record CreateAttributeRequest(@NotBlank String code,@NotBlank String name,String description,
                                     @NotNull AttributeDataType dataType,String unitOfMeasureCode) {
    AttributeDetails toDomain() { return new AttributeDetails(code,name,description,dataType,unitOfMeasureCode); }
}
