package com.alexastudillo.productcatalog.api.attribute;
import com.alexastudillo.productcatalog.domain.attribute.OptionDetails;
import jakarta.validation.constraints.NotBlank;

public record CreateOptionRequest(@NotBlank String attributeId,@NotBlank String code,@NotBlank String label,String description,Integer sortOrder) {
    OptionDetails toDomain() { return new OptionDetails(code,label,description,sortOrder==null?0:sortOrder); }
}
