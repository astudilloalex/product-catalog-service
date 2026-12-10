package com.alexastudillo.productcatalog.api.category;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.category.CategoryPatch;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.UUID;

public class PatchCategoryRequest {
    private PatchField<String> code=PatchField.omitted(),name=PatchField.omitted(),description=PatchField.omitted();
    private PatchField<UUID> parentId=PatchField.omitted();
    private PatchField<Integer> sortOrder=PatchField.omitted();
    @JsonSetter public void setCode(String value) { code=PatchField.of(value); }
    @JsonSetter public void setName(String value) { name=PatchField.of(value); }
    @JsonSetter public void setDescription(String value) { description=PatchField.of(value); }
    @JsonSetter public void setParentId(String value) { parentId=PatchField.of(ApiInputs.optionalUuid(value,"INVALID_PARENT_ID")); }
    @JsonSetter public void setSortOrder(Integer value) { sortOrder=PatchField.of(value); }
    CategoryPatch toCommand() { return new CategoryPatch(code,name,description,parentId,sortOrder); }
}
