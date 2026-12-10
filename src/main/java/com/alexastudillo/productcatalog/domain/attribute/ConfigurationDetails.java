package com.alexastudillo.productcatalog.domain.attribute;
import com.alexastudillo.productcatalog.domain.DomainViolation;

public record ConfigurationDetails(AttributeScope scope,boolean required,boolean variantAxis,int sortOrder) {
    public ConfigurationDetails {
        if (scope==null) throw DomainViolation.invalid("INVALID_ATTRIBUTE_SCOPE");
        if (sortOrder<0) throw DomainViolation.invalid("INVALID_SORT_ORDER");
        if (variantAxis && (scope!=AttributeScope.VARIANT || !required)) throw DomainViolation.invalid("INVALID_VARIANT_AXIS");
    }
}
