package com.alexastudillo.productcatalog.api.configuration;

import com.alexastudillo.productcatalog.application.PatchField;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationPatch;
import com.alexastudillo.productcatalog.domain.attribute.AttributeScope;
import com.fasterxml.jackson.annotation.JsonSetter;

public class PatchConfigurationRequest {
    private PatchField<AttributeScope> scope=PatchField.omitted();
    private PatchField<Boolean> required=PatchField.omitted(),axis=PatchField.omitted();
    private PatchField<Integer> order=PatchField.omitted();
    @JsonSetter public void setScope(AttributeScope value) { scope=PatchField.of(value); }
    @JsonSetter("isRequired") public void setRequired(Boolean value) { required=PatchField.of(value); }
    @JsonSetter("isVariantAxis") public void setVariantAxis(Boolean value) { axis=PatchField.of(value); }
    @JsonSetter("sortOrder") public void setSortOrder(Integer value) { order=PatchField.of(value); }
    ConfigurationPatch toCommand() { return new ConfigurationPatch(scope,required,axis,order); }
}
