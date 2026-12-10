package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.search.*;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import com.alexastudillo.productcatalog.domain.barcode.*;
import com.alexastudillo.productcatalog.domain.item.ItemType;
import java.util.*;

public record SearchFilterRequest(String code,String name,ItemType itemType,CatalogStatus status,
                                  List<String> categoryIds,MatchMode categoryMatch,List<String> brandIds,MatchMode brandMatch,
                                  String variantSku,String barcode,BarcodeType barcodeType,Boolean available,
                                  List<SearchAttributeFilterRequest> attributeFilters) {
    public SearchCriteria toDomain() {
        if(barcode==null && barcodeType!=null) throw CatalogException.invalid("INVALID_BARCODE_FILTER");
        if(attributeFilters!=null && (attributeFilters.size()>10 || attributeFilters.stream().anyMatch(Objects::isNull))) {
            throw CatalogException.invalid("SEARCH_COMPLEXITY_LIMIT");
        }
        return new SearchCriteria(code,name,itemType,status,new IdMatch(ids(categoryIds),categoryMatch),new IdMatch(ids(brandIds),brandMatch),
                variantSku,barcode==null?List.of():BarcodeIdentity.candidates(barcode,barcodeType),available,
                attributeFilters==null?List.of():attributeFilters.stream().map(SearchAttributeFilterRequest::toDomain).toList());
    }
    private List<UUID> ids(List<String> values) {
        if(values==null) return List.of();
        if(values.size()>50) throw CatalogException.invalid("INVALID_SEARCH_ID_SET");
        return values.stream().map(id -> ApiInputs.uuid(id,"INVALID_SEARCH_ID")).toList();
    }
}
