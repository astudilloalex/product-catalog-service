package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.application.PageResult;
import com.alexastudillo.productcatalog.application.search.CatalogItemSummary;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import com.alexastudillo.productcatalog.domain.item.ItemType;
import java.time.Instant;
import java.util.*;

public record SearchSummaryResponse(UUID id,UUID companyId,String code,String name,String description,ItemType itemType,CatalogStatus status,
                                    Instant createdAt,String createdBy,Instant updatedAt,String updatedBy,List<UUID> categoryIds,
                                    List<UUID> brandIds,boolean effectiveAvailable,String mediaReference) {
    public static SearchSummaryResponse from(CatalogItemSummary summary) {
        var item=summary.item();var d=item.details();var a=item.audit();
        return new SearchSummaryResponse(item.id(),item.company().value(),d.code(),d.name(),d.description(),d.type(),item.status(),
                a.createdAt(),a.createdBy(),a.updatedAt(),a.updatedBy(),summary.categoryIds(),summary.brandIds(),
                summary.effectiveAvailable(),summary.mediaReference());
    }
    public static PageResult<SearchSummaryResponse> page(PageResult<CatalogItemSummary> page) {
        return new PageResult<>(page.items().stream().map(SearchSummaryResponse::from).toList(),page.page(),page.limit(),page.total());
    }
}
