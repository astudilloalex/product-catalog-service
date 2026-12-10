package com.alexastudillo.productcatalog.application.category;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.category.CatalogCategory;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface CategoryRepository {
    record Filters(UUID parentId, boolean rootsOnly, Boolean active,String code) {}
    Uni<Void> lockHierarchy(CompanyId company);
    Uni<CatalogCategory> insert(CatalogCategory category);
    Uni<CatalogCategory> update(CatalogCategory category);
    Uni<Optional<CatalogCategory>> find(CompanyId company, UUID id);
    Uni<List<UUID>> ancestors(CompanyId company, UUID start);
    Uni<Integer> subtreeDepth(CompanyId company, UUID root);
    Uni<List<CategoryTreeNode>> tree(CompanyId company, UUID root);
    Uni<PageResult<CatalogCategory>> list(CompanyId company, Filters filters, PageRequest page);
}
