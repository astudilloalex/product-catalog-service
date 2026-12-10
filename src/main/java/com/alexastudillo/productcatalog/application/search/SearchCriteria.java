package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.barcode.BarcodeIdentity;
import com.alexastudillo.productcatalog.domain.item.ItemType;
import java.util.*;

public record SearchCriteria(String code,String name,ItemType itemType,CatalogStatus status,IdMatch categories,IdMatch brands,
                             String variantSku,List<BarcodeIdentity> barcodes,Boolean available,List<AttributeCriterion> attributes) {
    public SearchCriteria {
        if(code!=null) code=CatalogText.required(code,64,"INVALID_CODE");
        if(name!=null) name=CatalogText.required(name,200,"INVALID_NAME_FILTER");
        if(variantSku!=null) variantSku=CatalogText.required(variantSku,100,"INVALID_SKU");
        categories=categories==null?new IdMatch(List.of(),null):categories;
        brands=brands==null?new IdMatch(List.of(),null):brands;
        barcodes=barcodes==null?List.of():List.copyOf(barcodes);
        attributes=attributes==null?List.of():List.copyOf(attributes);
        if(attributes.size()>10 || barcodes.size()>2) throw DomainViolation.invalid("SEARCH_COMPLEXITY_LIMIT");
    }
    public static SearchCriteria empty() { return new SearchCriteria(null,null,null,null,null,null,null,null,null,null); }
}
