package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.attribute.OptionPatch;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchOptionRequest {
    private PatchField<String> code=PatchField.omitted(),label=PatchField.omitted(),description=PatchField.omitted();
    private PatchField<Integer> sortOrder=PatchField.omitted();
    @JsonSetter public void setCode(String value) { code=PatchField.of(value); }
    @JsonSetter public void setLabel(String value) { label=PatchField.of(value); }
    @JsonSetter public void setDescription(String value) { description=PatchField.of(value); }
    @JsonSetter public void setSortOrder(Integer value) { sortOrder=PatchField.of(value); }
    OptionPatch toCommand() { return new OptionPatch(code,label,description,sortOrder); }
}
