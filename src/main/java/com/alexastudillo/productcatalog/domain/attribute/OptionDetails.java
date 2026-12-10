package com.alexastudillo.productcatalog.domain.attribute;
import com.alexastudillo.productcatalog.domain.*;

public record OptionDetails(String code,String label,String description,int sortOrder) {
    public OptionDetails {
        code=CatalogText.required(code,64,"INVALID_CODE");
        label=CatalogText.required(label,150,"INVALID_LABEL");
        if (sortOrder<0) throw DomainViolation.invalid("INVALID_SORT_ORDER");
    }
}
