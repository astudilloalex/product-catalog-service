package com.alexastudillo.productcatalog.application.item;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import io.smallrye.mutiny.Uni;
import java.util.Optional;
import java.util.UUID;

public interface CatalogItemRepository {
    Uni<CatalogItem> insert(CatalogItem item);
    Uni<Optional<CatalogItem>> find(CompanyId company, UUID id);
    Uni<Optional<CatalogItem>> lock(CompanyId company, UUID id);
    Uni<CatalogItem> update(CatalogItem item);
    Uni<PageResult<CatalogItem>> list(CompanyId company, ItemFilters filters, PageRequest page);
}
