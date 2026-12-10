package com.alexastudillo.productcatalog.application.configuration;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class ConfigurationUseCases {
    @Inject ConfigurationRepository repository;
    @Inject CatalogItemRepository items;
    @Inject AttributeRepository attributes;
    @Inject TransactionPort transactions;
    @Inject CompanyAccessPort access;
    @Inject RequestContext context;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    public Uni<List<ItemAttributeConfiguration>> list(CompanyId company,UUID itemId) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,itemId).chain(item -> {
            if (item.isEmpty()) throw CatalogException.notFound();
            return repository.configurations(company,itemId);
        }));
    }
    public Uni<ItemAttributeConfiguration> put(CompanyId company,UUID itemId,UUID attributeId,ConfigurationDetails desired) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,itemId).chain(item ->
                repository.configuration(company,itemId,attributeId).chain(existing -> save(item,attributeId,existing.orElse(null),desired))));
    }
    public Uni<ItemAttributeConfiguration> patch(CompanyId company,UUID itemId,UUID attributeId,ConfigurationPatch patch) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,itemId).chain(item ->
                repository.configuration(company,itemId,attributeId).chain(value -> {
                    var original=value.orElseThrow(CatalogException::notFound);
                    return save(item,attributeId,original,patch.apply(original.details()));
                })));
    }
    private Uni<CatalogItem> lockItem(CompanyId company,UUID itemId) {
        return attributes.lockCatalog(company).chain(() -> items.lock(company,itemId)).map(value -> {
            var item=value.orElseThrow(CatalogException::notFound);
            if (item.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
            return item;
        });
    }
    private Uni<ItemAttributeConfiguration> save(CatalogItem item,UUID attributeId,ItemAttributeConfiguration original,ConfigurationDetails desired) {
        if (original!=null && original.details().equals(desired)) return Uni.createFrom().item(original);
        return attributes.find(item.company(),attributeId).chain(value -> {
            var definition=value.orElseThrow(CatalogException::notFound);
            if (!definition.active()) throw CatalogException.conflict("INACTIVE_ATTRIBUTE");
            return repository.facts(item.company(),item.id(),attributeId).chain(facts -> {
                ConfigurationRules.validate(original==null?null:original.details(),desired,definition.details().dataType(),item.status(),facts);
                return persist(item,attributeId,original,desired);
            });
        });
    }
    private Uni<ItemAttributeConfiguration> persist(CatalogItem item,UUID attributeId,ItemAttributeConfiguration original,ConfigurationDetails desired) {
        var changed=original==null ? ItemAttributeConfiguration.create(item.company(),item.id(),attributeId,desired,Audit.create(context.actor(),clock.now()))
                : original.update(desired,context.actor(),clock.now());
        var write=original==null?repository.insert(changed):repository.update(changed);
        return write.call(value -> emit(item.id(),attributeId,original,value));
    }
    public Uni<Void> delete(CompanyId company,UUID itemId,UUID attributeId) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,itemId).chain(item ->
                repository.configuration(company,itemId,attributeId).chain(value -> {
                    if (value.isEmpty()) return Uni.createFrom().voidItem();
                    var original=value.get();
                    return repository.facts(company,itemId,attributeId).chain(facts -> {
                        ConfigurationRules.validateRemoval(original.details(),item.status(),facts);
                        return repository.remove(company,itemId,attributeId).call(() -> emit(itemId,attributeId,original,null));
                    });
                })));
    }
    private Uni<Void> emit(UUID itemId,UUID attributeId,ItemAttributeConfiguration before,ItemAttributeConfiguration after) {
        var payload=new LinkedHashMap<String,Object>();payload.put("attributeId",attributeId);
        payload.put("before",snapshot(before));payload.put("after",snapshot(after));
        return outbox.emit(new EventChange(itemId,"ITEM",EventType.ITEM_ATTRIBUTE_CONFIGURATION_CHANGED,payload));
    }
    private Map<String,Object> snapshot(ItemAttributeConfiguration value) {
        if (value==null) return null;
        var d=value.details();
        return Map.of("scope",d.scope(),"isRequired",d.required(),"isVariantAxis",d.variantAxis(),"sortOrder",d.sortOrder());
    }
}
