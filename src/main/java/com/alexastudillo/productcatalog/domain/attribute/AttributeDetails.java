package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;

public record AttributeDetails(String code,String name,String description,AttributeDataType dataType,String unitOfMeasureCode) {
    public AttributeDetails {
        code=CatalogText.required(code,64,"INVALID_CODE");
        name=CatalogText.required(name,150,"INVALID_NAME");
        if (dataType==null) throw DomainViolation.invalid("INVALID_ATTRIBUTE_TYPE");
        if (unitOfMeasureCode!=null) {
            if (!dataType.numeric()) throw DomainViolation.invalid("UNIT_REQUIRES_NUMERIC_ATTRIBUTE");
            unitOfMeasureCode=CatalogText.required(unitOfMeasureCode,16,"INVALID_UNIT_CODE");
        }
    }
}
