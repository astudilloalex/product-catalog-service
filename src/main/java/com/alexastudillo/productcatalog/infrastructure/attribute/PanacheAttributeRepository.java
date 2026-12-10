package com.alexastudillo.productcatalog.infrastructure.attribute;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.AttributeDefinition;
import io.quarkus.hibernate.reactive.panache.*;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheAttributeRepository implements AttributeRepository,PanacheRepositoryBase<AttributeDefinitionEntity,UUID> {
    private static final String SCOPED="companyId = ?1 and id = ?2";
    public Uni<Void> lockCatalog(CompanyId company) {
        return Panache.getSession().chain(session -> session.createNativeQuery("""
            select 1 from pg_advisory_xact_lock(hashtextextended(cast(:company as text),42107))
            """,Integer.class).setParameter("company",company.value().toString()).getSingleResult()).replaceWithVoid();
    }
    public Uni<AttributeDefinition> insert(AttributeDefinition value) {
        return persistAndFlush(AttributeDefinitionEntity.from(value)).map(AttributeDefinitionEntity::toDomain);
    }
    public Uni<AttributeDefinition> update(AttributeDefinition value) {
        return find(SCOPED,value.company().value(),value.id()).firstResult().chain(entity -> {
            if (entity==null) throw CatalogException.notFound();
            entity.apply(value);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Optional<AttributeDefinition>> find(CompanyId company,UUID id) {
        return find(SCOPED,company.value(),id).firstResult().map(entity -> Optional.ofNullable(entity).map(AttributeDefinitionEntity::toDomain));
    }
    public Uni<List<AttributeDefinition>> findByIds(CompanyId company,Set<UUID> ids) {
        if(ids.isEmpty()) return Uni.createFrom().item(List.of());
        return find("companyId = :company and id in :ids",Map.of("company",company.value(),"ids",ids)).list()
                .map(rows -> rows.stream().map(AttributeDefinitionEntity::toDomain).toList());
    }
    public Uni<PageResult<AttributeDefinition>> list(CompanyId company,Filters filters,PageRequest page) {
        var params=new HashMap<String,Object>();params.put("company",company.value());
        var query=new StringBuilder("companyId = :company");
        if (filters.code()!=null) { query.append(" and code = :code");params.put("code",CodePolicy.normalize(filters.code(),64)); }
        if (filters.name()!=null) { query.append(" and locate(:name,lower(name)) > 0");params.put("name",CodePolicy.normalize(filters.name(),150).toLowerCase(Locale.ROOT)); }
        if (filters.active()!=null) { query.append(" and active = :active");params.put("active",filters.active()); }
        if (filters.dataType()!=null) { query.append(" and dataType = :type");params.put("type",filters.dataType()); }
        var selected=find(query.toString(),Sort.by("name").and("id"),params).page(Page.of(page.page(),page.limit()));
        return selected.count().chain(total -> selected.list().map(rows ->
                new PageResult<>(rows.stream().map(AttributeDefinitionEntity::toDomain).toList(),page.page(),page.limit(),total)));
    }
    public Uni<References> references(CompanyId company,UUID attributeId) {
        return Panache.getSession().chain(session -> session.createNativeQuery("""
            select exists(select 1 from catalog_item_attributes where company_id=:company and attribute_id=:id),
                   exists(select 1 from attribute_options where company_id=:company and attribute_id=:id)
            """,Object[].class).setParameter("company",company.value()).setParameter("id",attributeId).getSingleResult())
                .map(row -> new References((Boolean)row[0],(Boolean)row[1]));
    }
}
