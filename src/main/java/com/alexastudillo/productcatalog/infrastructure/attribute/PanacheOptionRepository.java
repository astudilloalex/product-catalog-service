package com.alexastudillo.productcatalog.infrastructure.attribute;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.OptionRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.AttributeOption;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;

@ApplicationScoped
public class PanacheOptionRepository implements OptionRepository,PanacheRepositoryBase<AttributeOptionEntity,UUID> {
    private static final String SCOPED="companyId = ?1 and attributeId = ?2 and id = ?3";
    public Uni<AttributeOption> insert(AttributeOption value) {
        return persistAndFlush(AttributeOptionEntity.from(value)).map(AttributeOptionEntity::toDomain);
    }
    public Uni<AttributeOption> update(AttributeOption value) {
        return find(SCOPED,value.company().value(),value.attributeId(),value.id()).firstResult().chain(entity -> {
            if (entity==null) throw CatalogException.notFound();
            entity.apply(value);return flush().replaceWith(entity.toDomain());
        });
    }
    public Uni<Optional<AttributeOption>> find(CompanyId company,UUID attributeId,UUID optionId) {
        return find(SCOPED,company.value(),attributeId,optionId).firstResult().map(entity -> Optional.ofNullable(entity).map(AttributeOptionEntity::toDomain));
    }
    public Uni<PageResult<AttributeOption>> list(CompanyId company,UUID attributeId,Boolean active,String code,PageRequest page) {
        var params=new HashMap<String,Object>();params.put("company",company.value());params.put("attribute",attributeId);
        var query="companyId = :company and attributeId = :attribute";
        if (code!=null) { query+=" and code = :code";params.put("code",CodePolicy.normalize(code,64)); }
        if (active!=null) { query+=" and active = :active";params.put("active",active); }
        var selected=find(query,Sort.by("sortOrder").and("code").and("id"),params).page(Page.of(page.page(),page.limit()));
        return selected.count().chain(total -> selected.list().map(rows ->
                new PageResult<>(rows.stream().map(AttributeOptionEntity::toDomain).toList(),page.page(),page.limit(),total)));
    }
}
