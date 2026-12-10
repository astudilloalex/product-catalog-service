package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import java.math.*;
import java.time.LocalDate;
import java.util.*;

public sealed interface AttributeValue permits AttributeValue.TextValue,AttributeValue.IntegerValue,AttributeValue.DecimalValue,
        AttributeValue.BooleanValue,AttributeValue.DateValue,AttributeValue.SingleSelect,AttributeValue.MultiSelect {
    AttributeDataType type();
    Object wireValue();

    record TextValue(String value) implements AttributeValue {
        public TextValue { if (value==null || value.isBlank()) throw DomainViolation.invalid("INVALID_TEXT_VALUE"); }
        public AttributeDataType type() { return AttributeDataType.TEXT; }
        public Object wireValue() { return value; }
    }
    record IntegerValue(long value) implements AttributeValue {
        public AttributeDataType type() { return AttributeDataType.INTEGER; }
        public Object wireValue() { return value; }
    }
    record DecimalValue(BigDecimal value) implements AttributeValue {
        public DecimalValue {
            if (value==null) throw DomainViolation.invalid("INVALID_DECIMAL_VALUE");
            try {
                if (value.signum()!=0 && (long)value.precision()-value.scale()>16) throw DomainViolation.invalid("INVALID_DECIMAL_VALUE");
                value=value.stripTrailingZeros();
                if (value.scale()>8) throw DomainViolation.invalid("INVALID_DECIMAL_VALUE");
                value=value.setScale(8,RoundingMode.UNNECESSARY);
                if (value.precision()>24) throw DomainViolation.invalid("INVALID_DECIMAL_VALUE");
            } catch (ArithmeticException error) { throw DomainViolation.invalid("INVALID_DECIMAL_VALUE"); }
        }
        public AttributeDataType type() { return AttributeDataType.DECIMAL; }
        public Object wireValue() { return value; }
    }
    record BooleanValue(boolean value) implements AttributeValue {
        public AttributeDataType type() { return AttributeDataType.BOOLEAN; }
        public Object wireValue() { return value; }
    }
    record DateValue(LocalDate value) implements AttributeValue {
        public DateValue { if (value==null || value.getYear()<1 || value.getYear()>9999) throw DomainViolation.invalid("INVALID_DATE_VALUE"); }
        public AttributeDataType type() { return AttributeDataType.DATE; }
        public Object wireValue() { return value; }
    }
    record SingleSelect(UUID value) implements AttributeValue {
        public SingleSelect { if (value==null) throw DomainViolation.invalid("INVALID_OPTION_ID"); }
        public AttributeDataType type() { return AttributeDataType.SINGLE_SELECT; }
        public Object wireValue() { return value; }
    }
    record MultiSelect(Set<UUID> value) implements AttributeValue {
        public MultiSelect {
            if (value==null || value.size()>1000 || value.stream().anyMatch(Objects::isNull)) throw DomainViolation.invalid("INVALID_OPTION_SET");
            value=Collections.unmodifiableSet(new TreeSet<>(value));
        }
        public static MultiSelect from(List<UUID> values) {
            if (values==null || values.size()>1000 || values.stream().anyMatch(Objects::isNull)) throw DomainViolation.invalid("INVALID_OPTION_SET");
            var set=new HashSet<>(values);
            if (set.size()!=values.size()) throw DomainViolation.invalid("DUPLICATE_OPTION_ID");
            return new MultiSelect(set);
        }
        public AttributeDataType type() { return AttributeDataType.MULTI_SELECT; }
        public Object wireValue() { return List.copyOf(value); }
    }
}
