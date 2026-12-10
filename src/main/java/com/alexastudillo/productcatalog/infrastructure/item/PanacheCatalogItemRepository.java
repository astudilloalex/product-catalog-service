package com.alexastudillo.productcatalog.infrastructure.item;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.item.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.*;

@ApplicationScoped
public class PanacheCatalogItemRepository implements CatalogItemRepository, PanacheRepositoryBase<CatalogItemEntity, UUID> {
    private static final String SCOPED = "companyId = ?1 and id = ?2";

    @Override public Uni<CatalogItem> insert(CatalogItem item) {
        return persistAndFlush(CatalogItemEntity.from(item)).map(CatalogItemEntity::toDomain);
    }
    @Override public Uni<Optional<CatalogItem>> find(CompanyId company, UUID id) {
        return find(SCOPED, company.value(), id).firstResult().map(this::optional);
    }
    @Override public Uni<Optional<CatalogItem>> lock(CompanyId company, UUID id) {
        return find(SCOPED, company.value(), id).withLock(LockModeType.PESSIMISTIC_WRITE)
                .firstResult().map(this::optional);
    }
    @Override public Uni<CatalogItem> update(CatalogItem item) {
        return find(SCOPED, item.company().value(), item.id()).firstResult().chain(entity -> {
            if (entity == null) throw CatalogException.notFound();
            entity.apply(item);
            return flush().replaceWith(entity.toDomain());
        });
    }
    private Optional<CatalogItem> optional(CatalogItemEntity entity) {
        return Optional.ofNullable(entity).map(CatalogItemEntity::toDomain);
    }

    @Override public Uni<PageResult<CatalogItem>> list(CompanyId company, ItemFilters filters, PageRequest page) {
        var params = new HashMap<String,Object>();
        params.put("company", company.value());
        var query = new StringBuilder("companyId = :company");
        add(query, params, "code", filters.code() == null ? null : CodePolicy.normalize(filters.code(), 64));
        add(query, params, "itemType", filters.itemType());
        add(query, params, "status", filters.status());
        if (filters.brandId() != null) {
            query.append(" and id in (select b.itemId from ItemBrandEntity b where b.companyId = :company and b.brandId = :brand)");
            params.put("brand",filters.brandId());
        }
        if (filters.name() != null) {
            query.append(" and locate(:name, lower(name)) > 0");
            params.put("name", CodePolicy.normalize(filters.name(), 200).toLowerCase(Locale.ROOT));
        }
        var selected = find(query.toString(), Sort.by("name").and("id"), params).page(Page.of(page.page(), page.limit()));
        return selected.count().chain(total -> selected.list().map(rows ->
                new PageResult<>(rows.stream().map(CatalogItemEntity::toDomain).toList(), page.page(), page.limit(), total)));
    }

    private void add(StringBuilder query, Map<String,Object> params, String field, Object value) {
        if (value != null) {
            query.append(" and ").append(field).append(" = :").append(field);
            params.put(field, value);
        }
    }
}
