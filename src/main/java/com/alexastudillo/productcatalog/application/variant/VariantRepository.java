package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface VariantRepository {
    record Filters(String sku,CatalogStatus status) {}
    Uni<CatalogVariant> insert(CatalogVariant variant);
    Uni<CatalogVariant> update(CatalogVariant variant);
    Uni<Optional<CatalogVariant>> find(CompanyId company,UUID itemId,UUID variantId);
    Uni<Optional<CatalogVariant>> lock(CompanyId company,UUID itemId,UUID variantId);
    Uni<Optional<CatalogVariant>> findCompanyVariant(CompanyId company,UUID variantId);
    Uni<Optional<CatalogVariant>> findBySku(CompanyId company,String sku);
    Uni<List<CatalogVariant>> activeVariants(CompanyId company,UUID itemId,boolean lock);
    Uni<Long> activeCount(CompanyId company,UUID itemId);
    Uni<PageResult<CatalogVariant>> list(CompanyId company,UUID itemId,Filters filters,PageRequest page);
}
