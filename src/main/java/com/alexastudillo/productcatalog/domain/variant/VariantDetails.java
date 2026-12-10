package com.alexastudillo.productcatalog.domain.variant;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import java.math.BigDecimal;
import java.util.Objects;

public record VariantDetails(String sku,String name,String unitOfMeasureCode,BigDecimal contentQuantity,String contentUnitOfMeasureCode) {
    public VariantDetails {
        sku=CatalogText.required(sku,100,"INVALID_SKU");
        if (name!=null) name=CatalogText.required(name,200,"INVALID_NAME");
        unitOfMeasureCode=CatalogText.required(unitOfMeasureCode,16,"INVALID_UNIT_CODE");
        if ((contentQuantity==null)!=(contentUnitOfMeasureCode==null)) throw DomainViolation.invalid("INVALID_CONTENT_PAIR");
        if (contentQuantity!=null) {
            contentQuantity=new AttributeValue.DecimalValue(contentQuantity).value();
            if (contentQuantity.signum()<=0) throw DomainViolation.invalid("INVALID_CONTENT_QUANTITY");
            contentUnitOfMeasureCode=CatalogText.required(contentUnitOfMeasureCode,16,"INVALID_UNIT_CODE");
        }
    }
    public boolean samePresentation(VariantDetails other) {
        return unitOfMeasureCode.equals(other.unitOfMeasureCode) && Objects.equals(contentQuantity,other.contentQuantity)
                && Objects.equals(contentUnitOfMeasureCode,other.contentUnitOfMeasureCode);
    }
}
