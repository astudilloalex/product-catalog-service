package com.alexastudillo.productcatalog.domain.variant;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import java.util.*;

public final class VariantValueRules {
    private VariantValueRules() {}
    public static void validate(ConfigurationDetails config,CatalogStatus status,AttributeValue before,AttributeValue desired) {
        AttributeValueValidator.requireScope(config,AttributeScope.VARIANT);
        if (desired==null) AttributeValueValidator.validateClear(config,status);
        if (config.variantAxis() && !Objects.equals(before,desired) && status!=CatalogStatus.DRAFT) {
            throw DomainViolation.conflict("VARIANT_IDENTITY_IMMUTABLE");
        }
    }
    public static Map<UUID,AttributeValue> finalAxes(Set<UUID> expected,Map<UUID,AttributeValue> original,Map<UUID,AttributeValue> changes) {
        var axes=new TreeMap<UUID,AttributeValue>();
        for (var id:expected) {
            var value=changes.containsKey(id)?changes.get(id):original.get(id);
            if (value==null || value instanceof AttributeValue.MultiSelect) throw DomainViolation.conflict("VARIANT_AXES_INCOMPLETE");
            axes.put(id,value);
        }
        return Map.copyOf(axes);
    }
}
