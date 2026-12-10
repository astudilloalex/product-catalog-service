package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import java.util.*;

public final class AttributeValueValidator {
    private AttributeValueValidator() {}
    public static void requireType(AttributeDataType type,AttributeValue value) {
        if (value!=null && value.type()!=type) throw DomainViolation.invalid("ATTRIBUTE_VALUE_TYPE_MISMATCH");
    }
    public static void requireScope(ConfigurationDetails details,AttributeScope scope) {
        if (details.scope()!=scope) throw DomainViolation.conflict("ATTRIBUTE_SCOPE_MISMATCH");
    }
    public static AttributeValue normalize(AttributeValue value) {
        return value instanceof AttributeValue.MultiSelect multi && multi.value().isEmpty()?null:value;
    }
    public static void validateClear(ConfigurationDetails details,CatalogStatus status) {
        if (details.variantAxis()) throw DomainViolation.conflict("VARIANT_AXIS_REQUIRED");
        if (details.required() && status==CatalogStatus.ACTIVE) throw DomainViolation.conflict("ACTIVE_REQUIRED_VALUE");
    }
    public static Set<UUID> newOptions(AttributeValue previous,AttributeValue desired) {
        var additions=new TreeSet<>(options(desired));additions.removeAll(options(previous));return additions;
    }
    public static boolean requiresActiveDefinition(AttributeValue previous,AttributeValue desired) {
        if (desired==null || Objects.equals(previous,desired)) return false;
        if (desired instanceof AttributeValue.MultiSelect) return !newOptions(previous,desired).isEmpty();
        return true;
    }
    public static Set<UUID> options(AttributeValue value) {
        if (value instanceof AttributeValue.SingleSelect single) return Set.of(single.value());
        if (value instanceof AttributeValue.MultiSelect multi) return multi.value();
        return Set.of();
    }
}
