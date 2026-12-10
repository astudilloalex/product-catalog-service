package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.api.ApiInputs;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.search.SearchCriteria;
import com.alexastudillo.productcatalog.domain.CompanyId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;

public record SearchRequest(@NotNull @Size(max=100) List<@NotNull String> companyIds,@Valid SearchFilterRequest filters,
                            Integer page,Integer limit) {
    public List<CompanyId> companies() {
        if(companyIds==null || companyIds.size()>100) throw CatalogException.invalid("INVALID_COMPANY_SCOPE");
        return companyIds.stream().map(id -> new CompanyId(ApiInputs.uuid(id,"INVALID_COMPANY_ID"))).toList();
    }
    public SearchCriteria criteria() { return filters==null?SearchCriteria.empty():filters.toDomain(); }
    public PageRequest pageRequest() { return new PageRequest(page==null?0:page,limit==null?20:limit); }
}
