package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import java.util.*;

public record CatalogItemSummary(CatalogItem item,List<UUID> categoryIds,List<UUID> brandIds,boolean effectiveAvailable,String mediaReference) {
    public CatalogItemSummary { categoryIds=List.copyOf(categoryIds);brandIds=List.copyOf(brandIds); }
}
