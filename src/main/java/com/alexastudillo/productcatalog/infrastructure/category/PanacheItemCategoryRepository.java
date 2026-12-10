package com.alexastudillo.productcatalog.infrastructure.category;

import com.alexastudillo.productcatalog.application.category.ItemCategoryRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.category.ItemCategoryLink;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheItemCategoryRepository implements ItemCategoryRepository,PanacheRepositoryBase<ItemCategoryEntity,ItemCategoryEntity.Key> {
    @Override public Uni<List<ItemCategoryLink>> links(CompanyId company,UUID item) {
        return find("companyId = ?1 and itemId = ?2",Sort.by("categoryId"),company.value(),item).list()
                .map(values -> values.stream().map(ItemCategoryEntity::toDomain).toList());
    }
    @Override public Uni<Void> add(CompanyId company,UUID item,ItemCategoryLink link) {
        return persistAndFlush(ItemCategoryEntity.from(company,item,link)).replaceWithVoid();
    }
    @Override public Uni<Void> remove(CompanyId company,UUID item,UUID category) {
        return delete("companyId = ?1 and itemId = ?2 and categoryId = ?3",company.value(),item,category).replaceWithVoid();
    }
}
