package com.alexastudillo.productcatalog.api.brand;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.brand.BrandPatch;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchBrandRequest {
    private PatchField<String> code=PatchField.omitted(),name=PatchField.omitted(),description=PatchField.omitted(),
            logoReference=PatchField.omitted(),websiteUrl=PatchField.omitted();
    @JsonSetter public void setCode(String value) { code=PatchField.of(value); }
    @JsonSetter public void setName(String value) { name=PatchField.of(value); }
    @JsonSetter public void setDescription(String value) { description=PatchField.of(value); }
    @JsonSetter public void setLogoReference(String value) { logoReference=PatchField.of(value); }
    @JsonSetter public void setWebsiteUrl(String value) { websiteUrl=PatchField.of(value); }
    BrandPatch toCommand() { return new BrandPatch(code,name,description,logoReference,websiteUrl); }
}
