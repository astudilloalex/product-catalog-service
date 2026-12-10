package com.alexastudillo.productcatalog.infrastructure.brand;

import com.alexastudillo.productcatalog.application.brand.ItemBrandRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.brand.ItemBrandLink;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.hibernate.reactive.panache.Panache;
import com.alexastudillo.productcatalog.application.*;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheItemBrandRepository implements ItemBrandRepository,PanacheRepositoryBase<ItemBrandEntity,ItemBrandEntity.Key> {
    @Override public Uni<List<ItemBrandLink>> links(CompanyId company,UUID item) {
        return find("companyId = ?1 and itemId = ?2",Sort.by("brandId"),company.value(),item).list()
                .map(values -> values.stream().map(ItemBrandEntity::toDomain).toList());
    }
    @Override public Uni<PageResult<UUID>> findItemIdsByBrands(CompanyId company,Set<UUID> brandIds,PageRequest page) {
        if (brandIds==null || brandIds.isEmpty() || brandIds.size()>100) throw CatalogException.invalid("INVALID_BRAND_FILTER");
        return Panache.getSession().chain(session -> session.createSelectionQuery(
                "select count(distinct itemId) from ItemBrandEntity where companyId=:company and brandId in :brands",Long.class)
                .setParameter("company",company.value()).setParameter("brands",brandIds).getSingleResult()
                .chain(total -> session.createSelectionQuery(
                        "select distinct itemId from ItemBrandEntity where companyId=:company and brandId in :brands order by itemId",UUID.class)
                        .setParameter("company",company.value()).setParameter("brands",brandIds)
                        .setFirstResult(page.offset()).setMaxResults(page.limit()).getResultList()
                        .map(items -> new PageResult<>(items,page.page(),page.limit(),total))));
    }
    @Override public Uni<Void> add(CompanyId company,UUID item,ItemBrandLink link) {
        return persistAndFlush(ItemBrandEntity.from(company,item,link)).replaceWithVoid();
    }
    @Override public Uni<Void> remove(CompanyId company,UUID item,UUID brand) {
        return delete("companyId = ?1 and itemId = ?2 and brandId = ?3",company.value(),item,brand).replaceWithVoid();
    }
}
