package com.alexastudillo.productcatalog.infrastructure.brand;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.brand.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.brand.CatalogBrand;
import io.quarkus.hibernate.reactive.panache.*;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheBrandRepository implements BrandRepository,PanacheRepositoryBase<CatalogBrandEntity,UUID> {
    private static final String SCOPED="companyId = ?1 and id = ?2";
    public Uni<Void> lockCatalog(CompanyId company) {
        return Panache.getSession().chain(session -> session.createNativeQuery("""
            select 1 from pg_advisory_xact_lock(hashtextextended(cast(:company as text),42106))
            """,Integer.class).setParameter("company",company.value().toString()).getSingleResult()).replaceWithVoid();
    }
    public Uni<CatalogBrand> insert(CatalogBrand brand) {
        return persistAndFlush(CatalogBrandEntity.from(brand)).map(CatalogBrandEntity::toDomain);
    }
    public Uni<CatalogBrand> update(CatalogBrand brand) {
        return find(SCOPED,brand.company().value(),brand.id()).firstResult().chain(entity -> {
            if (entity==null) throw CatalogException.notFound();
            entity.apply(brand);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Optional<CatalogBrand>> find(CompanyId company,UUID id) {
        return find(SCOPED,company.value(),id).firstResult().map(entity -> Optional.ofNullable(entity).map(CatalogBrandEntity::toDomain));
    }
    public Uni<PageResult<CatalogBrand>> list(CompanyId company,Filters filters,PageRequest page) {
        var params=new HashMap<String,Object>();params.put("company",company.value());
        var query=new StringBuilder("companyId = :company");
        if (filters.code()!=null) { query.append(" and code = :code");params.put("code",CodePolicy.normalize(filters.code(),64)); }
        if (filters.name()!=null) { query.append(" and locate(:name,lower(name)) > 0");params.put("name",CodePolicy.normalize(filters.name(),150).toLowerCase(Locale.ROOT)); }
        if (filters.active()!=null) { query.append(" and active = :active");params.put("active",filters.active()); }
        var selected=find(query.toString(),Sort.by("name").and("id"),params).page(Page.of(page.page(),page.limit()));
        return selected.count().chain(total -> selected.list().map(rows ->
                new PageResult<>(rows.stream().map(CatalogBrandEntity::toDomain).toList(),page.page(),page.limit(),total)));
    }
}
