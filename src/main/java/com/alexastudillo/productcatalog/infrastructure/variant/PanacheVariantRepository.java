package com.alexastudillo.productcatalog.infrastructure.variant;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.variant.VariantRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.*;

@ApplicationScoped
public class PanacheVariantRepository implements VariantRepository,PanacheRepositoryBase<CatalogVariantEntity,UUID> {
    private static final String SCOPED="companyId = ?1 and itemId = ?2 and id = ?3";
    public Uni<CatalogVariant> insert(CatalogVariant value) {
        return persistAndFlush(CatalogVariantEntity.from(value)).map(CatalogVariantEntity::toDomain);
    }
    public Uni<CatalogVariant> update(CatalogVariant value) {
        return find(SCOPED,value.company().value(),value.itemId(),value.id()).firstResult().chain(entity -> {
            if (entity==null) throw CatalogException.notFound();
            entity.apply(value);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Optional<CatalogVariant>> find(CompanyId company,UUID itemId,UUID variantId) {
        return find(SCOPED,company.value(),itemId,variantId).firstResult().map(this::optional);
    }
    public Uni<Optional<CatalogVariant>> lock(CompanyId company,UUID itemId,UUID variantId) {
        return find(SCOPED,company.value(),itemId,variantId).withLock(LockModeType.PESSIMISTIC_WRITE).firstResult().map(this::optional);
    }
    public Uni<Optional<CatalogVariant>> findCompanyVariant(CompanyId company,UUID variantId) {
        return find("companyId = ?1 and id = ?2",company.value(),variantId).firstResult().map(this::optional);
    }
    public Uni<Optional<CatalogVariant>> findBySku(CompanyId company,String sku) {
        return find("companyId = ?1 and sku = ?2",company.value(),sku).firstResult().map(this::optional);
    }
    private Optional<CatalogVariant> optional(CatalogVariantEntity value) { return Optional.ofNullable(value).map(CatalogVariantEntity::toDomain); }
    public Uni<List<CatalogVariant>> activeVariants(CompanyId company,UUID itemId,boolean lock) {
        var selected=find("companyId = ?1 and itemId = ?2 and status = ?3",Sort.by("id"),
                company.value(),itemId,com.alexastudillo.productcatalog.domain.CatalogStatus.ACTIVE);
        if(lock) selected=selected.withLock(LockModeType.PESSIMISTIC_WRITE);
        return selected.list().map(rows -> rows.stream().map(CatalogVariantEntity::toDomain).toList());
    }
    public Uni<Long> activeCount(CompanyId company,UUID itemId) {
        return count("companyId = ?1 and itemId = ?2 and status = ?3",company.value(),itemId,
                com.alexastudillo.productcatalog.domain.CatalogStatus.ACTIVE);
    }
    public Uni<PageResult<CatalogVariant>> list(CompanyId company,UUID itemId,Filters filters,PageRequest page) {
        var params=new HashMap<String,Object>();params.put("company",company.value());params.put("item",itemId);
        var hql=new StringBuilder("companyId = :company and itemId = :item");
        if (filters.sku()!=null) { hql.append(" and sku = :sku");params.put("sku",CodePolicy.normalize(filters.sku(),100)); }
        if (filters.status()!=null) { hql.append(" and status = :status");params.put("status",filters.status()); }
        var selected=find(hql.toString(),Sort.by("sku").and("id"),params).page(Page.of(page.page(),page.limit()));
        return selected.count().chain(total -> selected.list().map(rows ->
                new PageResult<>(rows.stream().map(CatalogVariantEntity::toDomain).toList(),page.page(),page.limit(),total)));
    }
}
