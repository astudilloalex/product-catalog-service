package com.alexastudillo.productcatalog.domain.lifecycle;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.alexastudillo.productcatalog.domain.variant.*;
import java.util.*;

public final class ActivationRules {
    private ActivationRules() {}
    public static void requireValues(Map<UUID,ConfigurationDetails> configs,Map<UUID,AttributeDataType> types,
                                     Map<UUID,AttributeValue> values,AttributeScope scope) {
        for(var entry:values.entrySet()) {
            var config=configs.get(entry.getKey());
            if(config==null || config.scope()!=scope || types.get(entry.getKey())!=entry.getValue().type()) {
                throw DomainViolation.conflict("INVALID_STORED_ATTRIBUTE_VALUE");
            }
        }
        configs.forEach((id,config) -> {
            if(config.scope()==scope && config.required() && AttributeValueValidator.normalize(values.get(id))==null) {
                throw DomainViolation.conflict(scope==AttributeScope.ITEM?"MISSING_REQUIRED_ITEM_VALUE":"MISSING_REQUIRED_VARIANT_VALUE");
            }
        });
    }
    public static void requireIdentity(CatalogVariant variant,Map<UUID,ConfigurationDetails> configs,Map<UUID,AttributeValue> values) {
        var expected=new TreeSet<UUID>();
        configs.forEach((id,config)->{ if(config.variantAxis()) expected.add(id); });
        var axes=VariantValueRules.finalAxes(expected,values,Map.of());
        if(!CombinationKey.compute(variant.details(),axes).equals(variant.combinationKey())) {
            throw DomainViolation.conflict("INVALID_VARIANT_IDENTITY");
        }
    }
    public static void requireActiveVariantCount(long count) {
        if(count<1) throw DomainViolation.conflict("ITEM_REQUIRES_ACTIVE_VARIANT");
    }
}
