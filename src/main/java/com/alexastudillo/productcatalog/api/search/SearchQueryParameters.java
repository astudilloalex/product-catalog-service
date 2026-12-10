package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.api.barcode.BarcodeResource;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.search.*;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import com.alexastudillo.productcatalog.domain.item.ItemType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.*;
import java.util.*;

public class SearchQueryParameters {
    @QueryParam("code") public String code;
    @QueryParam("name") public String name;
    @QueryParam("itemType") public String itemType;
    @QueryParam("status") public String status;
    @QueryParam("categoryId") public List<String> categoryIds;
    @QueryParam("categoryMatch") public String categoryMatch;
    @QueryParam("brandId") public List<String> brandIds;
    @QueryParam("brandMatch") public String brandMatch;
    @QueryParam("variantSku") public String variantSku;
    @QueryParam("barcode") public String barcode;
    @QueryParam("barcodeType") public String barcodeType;
    @QueryParam("available") public String available;
    @QueryParam("attributeFilter") public List<String> attributeFilters;
    @QueryParam("page") @DefaultValue("0") public String page;
    @QueryParam("limit") @DefaultValue("20") public String limit;

    public SearchCriteria criteria(ObjectMapper mapper) {
        return new SearchFilterRequest(code,name,enumeration(ItemType.class,itemType),enumeration(CatalogStatus.class,status),
                categoryIds,enumeration(MatchMode.class,categoryMatch),brandIds,enumeration(MatchMode.class,brandMatch),
                variantSku,barcode,BarcodeResource.type(barcodeType),ApiInputs.optionalBoolean(available,"INVALID_AVAILABILITY_FILTER"),
                attributes(mapper)).toDomain();
    }
    public PageRequest pageRequest() { return ApiInputs.page(page,limit); }
    private List<SearchAttributeFilterRequest> attributes(ObjectMapper mapper) {
        if(attributeFilters==null) return List.of();
        if(attributeFilters.size()>10) throw CatalogException.invalid("SEARCH_COMPLEXITY_LIMIT");
        return attributeFilters.stream().map(value -> parseAttribute(mapper,value)).toList();
    }
    private SearchAttributeFilterRequest parseAttribute(ObjectMapper mapper,String value) {
        if(value==null || value.length()>2048) throw CatalogException.invalid("INVALID_ATTRIBUTE_FILTER");
        try { return mapper.readValue(value,SearchAttributeFilterRequest.class); }
        catch(JsonProcessingException error) { throw CatalogException.invalid("INVALID_ATTRIBUTE_FILTER"); }
    }
    public static <E extends Enum<E>> E enumeration(Class<E> type,String value) {
        if(value==null) return null;
        try { return Enum.valueOf(type,value); }
        catch(IllegalArgumentException error) { throw CatalogException.invalid("INVALID_SEARCH_FILTER"); }
    }
}
