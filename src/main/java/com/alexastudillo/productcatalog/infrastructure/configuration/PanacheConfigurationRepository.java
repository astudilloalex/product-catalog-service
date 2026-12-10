package com.alexastudillo.productcatalog.infrastructure.configuration;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.quarkus.hibernate.reactive.panache.*;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheConfigurationRepository implements ConfigurationRepository,PanacheRepositoryBase<ItemAttributeConfigurationEntity,ItemAttributeConfigurationEntity.Key> {
    private static final String SCOPED="companyId = ?1 and itemId = ?2 and attributeId = ?3";
    private static final String FACTS="""
        select
          exists(
            select 1 from catalog_item_attribute_values where company_id=:company and catalog_item_id=:item and attribute_id=:attribute
            union all select 1 from catalog_variant_attribute_values where company_id=:company and catalog_item_id=:item and attribute_id=:attribute
            union all select 1 from catalog_item_attribute_selected_options where company_id=:company and catalog_item_id=:item and attribute_id=:attribute
            union all select 1 from catalog_variant_attribute_selected_options where company_id=:company and catalog_item_id=:item and attribute_id=:attribute
          ),
          exists(select 1 from catalog_item_variants where company_id=:company and catalog_item_id=:item),
          exists(select 1 from catalog_item_variants where company_id=:company and catalog_item_id=:item and status='ACTIVE'),
          exists(
            select 1 from catalog_item_attribute_values where company_id=:company and catalog_item_id=:item and attribute_id=:attribute
            union all select 1 from catalog_item_attribute_selected_options where company_id=:company and catalog_item_id=:item and attribute_id=:attribute
          ),
          exists(select 1 from catalog_item_variants v
            where v.company_id=:company and v.catalog_item_id=:item and v.status='ACTIVE'
            and not exists(select 1 from catalog_variant_attribute_values a
              where a.company_id=v.company_id and a.catalog_item_id=v.catalog_item_id and a.variant_id=v.id and a.attribute_id=:attribute)
            and not exists(select 1 from catalog_variant_attribute_selected_options a
              where a.company_id=v.company_id and a.catalog_item_id=v.catalog_item_id and a.variant_id=v.id and a.attribute_id=:attribute)
          )
        """;
    public Uni<List<ItemAttributeConfiguration>> configurations(CompanyId company,UUID itemId) {
        return find("companyId = ?1 and itemId = ?2",Sort.by("sortOrder").and("attributeId"),company.value(),itemId).list()
                .map(values -> values.stream().map(ItemAttributeConfigurationEntity::toDomain).toList());
    }
    public Uni<Optional<ItemAttributeConfiguration>> configuration(CompanyId company,UUID itemId,UUID attributeId) {
        return find(SCOPED,company.value(),itemId,attributeId).firstResult()
                .map(value -> Optional.ofNullable(value).map(ItemAttributeConfigurationEntity::toDomain));
    }
    public Uni<ItemAttributeConfiguration> insert(ItemAttributeConfiguration value) {
        return persistAndFlush(ItemAttributeConfigurationEntity.from(value)).map(ItemAttributeConfigurationEntity::toDomain);
    }
    public Uni<ItemAttributeConfiguration> update(ItemAttributeConfiguration value) {
        return find(SCOPED,value.company().value(),value.itemId(),value.attributeId()).firstResult().chain(entity -> {
            if (entity==null) throw CatalogException.notFound();
            entity.apply(value);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Void> remove(CompanyId company,UUID itemId,UUID attributeId) {
        return delete(SCOPED,company.value(),itemId,attributeId).replaceWithVoid();
    }
    public Uni<ConfigurationFacts> facts(CompanyId company,UUID itemId,UUID attributeId) {
        return Panache.getSession().chain(session -> session.createNativeQuery(FACTS,Object[].class)
                .setParameter("company",company.value()).setParameter("item",itemId).setParameter("attribute",attributeId).getSingleResult())
                .map(row -> new ConfigurationFacts((Boolean)row[0],(Boolean)row[1],(Boolean)row[2],(Boolean)row[3],(Boolean)row[4]));
    }
}
