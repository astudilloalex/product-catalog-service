package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.attribute.AttributePatch;
import com.alexastudillo.productcatalog.domain.attribute.AttributeDataType;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchAttributeRequest {
    private PatchField<String> code=PatchField.omitted(),name=PatchField.omitted(),description=PatchField.omitted(),unitOfMeasureCode=PatchField.omitted();
    private PatchField<AttributeDataType> dataType=PatchField.omitted();
    @JsonSetter public void setCode(String value) { code=PatchField.of(value); }
    @JsonSetter public void setName(String value) { name=PatchField.of(value); }
    @JsonSetter public void setDescription(String value) { description=PatchField.of(value); }
    @JsonSetter public void setDataType(AttributeDataType value) { dataType=PatchField.of(value); }
    @JsonSetter public void setUnitOfMeasureCode(String value) { unitOfMeasureCode=PatchField.of(value); }
    AttributePatch toCommand() { return new AttributePatch(code,name,description,dataType,unitOfMeasureCode); }
}
