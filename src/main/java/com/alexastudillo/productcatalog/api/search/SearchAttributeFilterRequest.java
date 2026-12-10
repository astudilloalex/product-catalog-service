package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.api.value.AttributeValueInput;
import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.search.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.fasterxml.jackson.databind.JsonNode;

@io.quarkus.runtime.annotations.RegisterForReflection
public record SearchAttributeFilterRequest(String attributeId,AttributeScope scope,AttributeOperator operator,
                                           AttributeValueInput value,AttributeDataType rangeType,JsonNode minimum,JsonNode maximum) {
    public AttributeCriterion toDomain() {
        var id=ApiInputs.uuid(attributeId,"INVALID_ATTRIBUTE_ID");
        if(scope==null || operator==null) throw invalid();
        if(operator==AttributeOperator.RANGE) {
            if(value!=null || rangeType==null || !rangeType.numeric()) throw invalid();
            return AttributeCriterion.range(id,scope,bound(minimum),bound(maximum));
        }
        if(value==null || rangeType!=null || minimum!=null || maximum!=null) throw invalid();
        return AttributeCriterion.match(id,scope,operator,value.toDomain());
    }
    private AttributeValue bound(JsonNode node) {
        return node==null || node.isNull()?null:new AttributeValueInput(rangeType,node).toDomain();
    }
    private CatalogException invalid() { return CatalogException.invalid("INVALID_ATTRIBUTE_FILTER"); }
}
