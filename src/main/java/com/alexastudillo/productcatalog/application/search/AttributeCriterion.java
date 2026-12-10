package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import com.alexastudillo.productcatalog.domain.attribute.*;
import java.util.UUID;

public record AttributeCriterion(UUID attributeId,AttributeScope scope,AttributeOperator operator,AttributeDataType type,
                                 AttributeValue value,AttributeValue minimum,AttributeValue maximum) {
    public AttributeCriterion {
        if(attributeId==null || scope==null || operator==null || type==null) throw invalid();
        if(operator==AttributeOperator.RANGE) validateRange(type,value,minimum,maximum);
        else validateMatch(operator,type,value,minimum,maximum);
    }
    public static AttributeCriterion match(UUID id,AttributeScope scope,AttributeOperator operator,AttributeValue value) {
        if(value==null) throw invalid();
        return new AttributeCriterion(id,scope,operator,value.type(),value,null,null);
    }
    public static AttributeCriterion range(UUID id,AttributeScope scope,AttributeValue min,AttributeValue max) {
        if(min==null && max==null) throw invalid();
        return new AttributeCriterion(id,scope,AttributeOperator.RANGE,min==null?max.type():min.type(),null,min,max);
    }
    private static void validateMatch(AttributeOperator op,AttributeDataType type,AttributeValue value,AttributeValue min,AttributeValue max) {
        if(value==null || value.type()!=type || min!=null || max!=null) throw invalid();
        if(op==AttributeOperator.EQ && type==AttributeDataType.MULTI_SELECT) throw invalid();
        if(op!=AttributeOperator.EQ && !(value instanceof AttributeValue.MultiSelect)) throw invalid();
        if(value instanceof AttributeValue.MultiSelect multi && (multi.value().isEmpty() || multi.value().size()>50)) throw invalid();
        if(value instanceof AttributeValue.TextValue text && text.value().length()>512) throw invalid();
    }
    private static void validateRange(AttributeDataType type,AttributeValue value,AttributeValue min,AttributeValue max) {
        if(value!=null || !type.numeric() || (min==null && max==null)
                || (min!=null && min.type()!=type) || (max!=null && max.type()!=type)) throw invalid();
        if(min!=null && max!=null && compare(min,max)>0) throw invalid();
    }
    private static int compare(AttributeValue min,AttributeValue max) {
        if(min instanceof AttributeValue.IntegerValue first && max instanceof AttributeValue.IntegerValue second) {
            return Long.compare(first.value(),second.value());
        }
        return ((AttributeValue.DecimalValue)min).value().compareTo(((AttributeValue.DecimalValue)max).value());
    }
    private static DomainViolation invalid() { return DomainViolation.invalid("INVALID_ATTRIBUTE_FILTER"); }
}
