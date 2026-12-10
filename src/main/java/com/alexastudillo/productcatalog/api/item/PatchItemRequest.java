package com.alexastudillo.productcatalog.api.item;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.item.ItemPatch;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchItemRequest {
    private PatchField<String> code = PatchField.omitted();
    private PatchField<String> name = PatchField.omitted();
    private PatchField<String> description = PatchField.omitted();

    @JsonSetter public void setCode(String value) { code = PatchField.of(value); }
    @JsonSetter public void setName(String value) { name = PatchField.of(value); }
    @JsonSetter public void setDescription(String value) { description = PatchField.of(value); }

    ItemPatch toCommand() { return new ItemPatch(code, name, description); }
}
