package com.alexastudillo.productcatalog.application.brand;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.brand.CatalogBrand;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface BrandRepository {
    record Filters(String code,String name,Boolean active) {}
    Uni<Void> lockCatalog(CompanyId company);
    Uni<CatalogBrand> insert(CatalogBrand brand);
    Uni<CatalogBrand> update(CatalogBrand brand);
    Uni<Optional<CatalogBrand>> find(CompanyId company,UUID id);
    Uni<PageResult<CatalogBrand>> list(CompanyId company,Filters filters,PageRequest page);
}
