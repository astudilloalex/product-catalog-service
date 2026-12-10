package com.alexastudillo.productcatalog.domain.attribute;
import com.alexastudillo.productcatalog.domain.DomainViolation;
import java.util.Objects;

public final class AttributeRules {
    private AttributeRules() {}
    public static void validateChange(AttributeDetails original,AttributeDetails changed,boolean configured,boolean options) {
        if (original.dataType()!=changed.dataType() && (configured || options)) throw DomainViolation.conflict("ATTRIBUTE_TYPE_IMMUTABLE");
        if (configured && !Objects.equals(original.unitOfMeasureCode(),changed.unitOfMeasureCode())) {
            throw DomainViolation.conflict("ATTRIBUTE_UNIT_IMMUTABLE");
        }
    }
    public static void requireSelect(AttributeDataType type) {
        if (!type.select()) throw DomainViolation.conflict("ATTRIBUTE_NOT_SELECTABLE");
    }
}
