package com.alexastudillo.productcatalog.application.attribute;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class OptionUseCases {
    @Inject AttributeRepository attributes;
    @Inject OptionRepository repository;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;

    public Uni<AttributeOption> create(CompanyId company,UUID attributeId,OptionDetails details) {
        access.requireCompany(company);
        return transactions.write(() -> attributes.lockCatalog(company).chain(() -> definition(company,attributeId))
                .chain(attribute -> ids.next().map(id -> AttributeOption.create(id,attribute,details,context.actor(),clock.now())))
                .chain(repository::insert).call(option -> emit(option,EventType.ATTRIBUTE_OPTION_CREATED,Map.of("after",snapshot(option)))));
    }
    public Uni<AttributeOption> find(CompanyId company,UUID attributeId,UUID optionId) {
        access.requireCompany(company);return transactions.read(() -> require(company,attributeId,optionId));
    }
    public Uni<PageResult<AttributeOption>> list(CompanyId company,UUID attributeId,Boolean active,String code,PageRequest page) {
        access.requireCompany(company);
        return transactions.read(() -> definition(company,attributeId).chain(() -> repository.list(company,attributeId,active,code,page)));
    }
    public Uni<AttributeOption> update(CompanyId company,UUID attributeId,UUID optionId,OptionPatch patch) {
        access.requireCompany(company);
        return transactions.write(() -> attributes.lockCatalog(company).chain(() -> require(company,attributeId,optionId))
                .chain(original -> save(original,original.update(patch.apply(original.details()),context.actor(),clock.now()),EventType.ATTRIBUTE_OPTION_UPDATED)));
    }
    public Uni<AttributeOption> setActive(CompanyId company,UUID attributeId,UUID optionId,boolean active) {
        access.requireCompany(company);
        return transactions.write(() -> attributes.lockCatalog(company).chain(() -> definition(company,attributeId))
                .chain(attribute -> require(company,attributeId,optionId).chain(original -> {
                    if (active && !original.active() && !attribute.active()) throw CatalogException.conflict("INACTIVE_ATTRIBUTE");
                    return save(original,original.changeActive(active,context.actor(),clock.now()),EventType.ATTRIBUTE_OPTION_STATUS_CHANGED);
                })));
    }
    private Uni<AttributeOption> save(AttributeOption original,AttributeOption changed,EventType type) {
        if (original==changed) return Uni.createFrom().item(original);
        return repository.update(changed).call(value -> emit(value,type,Map.of("before",snapshot(original),"after",snapshot(value))));
    }
    private Uni<AttributeDefinition> definition(CompanyId company,UUID id) {
        return attributes.find(company,id).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<AttributeOption> require(CompanyId company,UUID attribute,UUID option) {
        return repository.find(company,attribute,option).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<Void> emit(AttributeOption value,EventType type,Map<String,Object> payload) {
        return outbox.emit(new EventChange(value.id(),"ATTRIBUTE_OPTION",type,payload));
    }
    private Map<String,Object> snapshot(AttributeOption value) {
        var result=new LinkedHashMap<String,Object>();var details=value.details();
        result.put("attributeId",value.attributeId());result.put("code",details.code());result.put("label",details.label());
        result.put("description",details.description());result.put("sortOrder",details.sortOrder());result.put("isActive",value.active());
        return result;
    }
}
