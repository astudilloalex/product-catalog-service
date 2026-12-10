package com.alexastudillo.productcatalog.application.configuration;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.attribute.*;

public record ConfigurationPatch(PatchField<AttributeScope> scope,PatchField<Boolean> required,
                                 PatchField<Boolean> variantAxis,PatchField<Integer> sortOrder) {
    public ConfigurationDetails apply(ConfigurationDetails existing) {
        var requiredValue=required.orElse(existing.required());var axisValue=variantAxis.orElse(existing.variantAxis());
        var order=sortOrder.orElse(existing.sortOrder());
        if (requiredValue==null || axisValue==null || order==null) throw CatalogException.invalid("INVALID_CONFIGURATION");
        return new ConfigurationDetails(scope.orElse(existing.scope()),requiredValue,axisValue,order);
    }
}
