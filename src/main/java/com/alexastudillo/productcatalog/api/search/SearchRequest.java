package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.application.PageRequest;
import com.alexastudillo.productcatalog.application.search.SearchCriteria;
import jakarta.validation.Valid;

public record SearchRequest(@Valid SearchFilterRequest filters, Integer page, Integer limit) {
    public SearchCriteria criteria() { return filters==null?SearchCriteria.empty():filters.toDomain(); }
    public PageRequest pageRequest() { return new PageRequest(page==null?0:page,limit==null?20:limit); }
}
