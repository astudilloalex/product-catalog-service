package com.alexastudillo.productcatalog.infrastructure.media;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.media.MediaRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.media.*;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheMediaRepository implements MediaRepository,PanacheRepositoryBase<CatalogMediaEntity,UUID> {
    private static final String ITEM="companyId = ?1 and itemId = ?2";
    private static final String SCOPED=ITEM+" and id = ?3";
    private static final Sort ORDER=Sort.by("sortOrder").and("id");
    public Uni<CatalogMedia> insert(CatalogMedia value) {
        return persistAndFlush(CatalogMediaEntity.from(value)).map(CatalogMediaEntity::toDomain);
    }
    public Uni<CatalogMedia> update(CatalogMedia value) {
        return find(SCOPED,value.company().value(),value.itemId(),value.id()).firstResult().chain(entity -> {
            if(entity==null) throw CatalogException.notFound();
            entity.apply(value);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Optional<CatalogMedia>> find(CompanyId company,UUID item,UUID media) {
        return find(SCOPED,company.value(),item,media).firstResult().map(value -> Optional.ofNullable(value).map(CatalogMediaEntity::toDomain));
    }
    public Uni<PageResult<CatalogMedia>> list(CompanyId company,UUID item,UUID variant,PageRequest page) {
        var selected=variant==null?find(ITEM,ORDER,company.value(),item):
                find(ITEM+" and variantId = ?3",ORDER,company.value(),item,variant);
        selected.page(Page.of(page.page(),page.limit()));
        return selected.count().chain(total -> selected.list().map(rows -> new PageResult<>(rows.stream().map(CatalogMediaEntity::toDomain).toList(),
                page.page(),page.limit(),total)));
    }
    public Uni<List<CatalogMedia>> forReorder(CompanyId company,UUID item) {
        return find(ITEM,ORDER,company.value(),item).page(Page.of(0,MediaOrder.MAX_ITEMS+1)).list()
                .map(rows -> rows.stream().map(CatalogMediaEntity::toDomain).toList());
    }
    public Uni<List<CatalogMedia>> preview(CompanyId company,UUID item,UUID variant) {
        var query=variant==null?find(ITEM+" and variantId is null",ORDER,company.value(),item):
                find(ITEM+" and (variantId is null or variantId = ?3)",ORDER,company.value(),item,variant);
        return query.page(Page.of(0,10)).list().map(rows -> rows.stream().map(CatalogMediaEntity::toDomain).toList());
    }
    public Uni<Void> remove(CompanyId company,UUID item,UUID media) {
        return delete(SCOPED,company.value(),item,media).replaceWithVoid();
    }
}
