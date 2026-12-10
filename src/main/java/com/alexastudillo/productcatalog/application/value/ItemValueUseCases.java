package com.alexastudillo.productcatalog.application.value;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationRepository;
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
public class ItemValueUseCases {
    @Inject ItemValueRepository repository;
    @Inject CatalogItemRepository items;
    @Inject AttributeRepository attributes;
    @Inject ConfigurationRepository configurations;
    @Inject SelectionValidator selections;
    @Inject TransactionPort transactions;
    @Inject CompanyAccessPort access;
    @Inject RequestContext context;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    public Uni<List<StoredAttributeValue>> list(CompanyId company,UUID itemId) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,itemId).chain(item -> {
            if (item.isEmpty()) throw CatalogException.notFound();
            return repository.values(company,itemId);
        }));
    }
    public Uni<StoredAttributeValue> set(CompanyId company,UUID itemId,UUID attributeId,AttributeValue desired) {
        access.requireCompany(company);
        return transactions.write(() -> attributes.lockCatalog(company).chain(() -> items.lock(company,itemId))
                .map(value -> {
                    var item=value.orElseThrow(CatalogException::notFound);
                    if (item.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
                    return item;
                }).chain(item -> mutate(item,attributeId,desired)));
    }
    private Uni<StoredAttributeValue> mutate(CatalogItem item,UUID attributeId,AttributeValue desired) {
        return configurations.configuration(item.company(),item.id(),attributeId).chain(value -> {
            var config=value.orElseThrow(CatalogException::notFound);
            AttributeValueValidator.requireScope(config.details(),AttributeScope.ITEM);
            return attributes.find(item.company(),attributeId).chain(definition ->
                    repository.value(item.company(),item.id(),attributeId).chain(current ->
                            change(item,config,definition.orElseThrow(CatalogException::notFound),current.orElse(null),desired)));
        });
    }
    private Uni<StoredAttributeValue> change(CatalogItem item,ItemAttributeConfiguration config,AttributeDefinition definition,
                                             StoredAttributeValue before,AttributeValue requested) {
        var previous=before==null?null:before.value();
        AttributeValueValidator.requireType(definition.details().dataType(),requested);
        AttributeValueValidator.requireType(definition.details().dataType(),previous);
        var desired=AttributeValueValidator.normalize(requested);
        if (desired==null) AttributeValueValidator.validateClear(config.details(),item.status());
        if (Objects.equals(previous,desired)) return Uni.createFrom().item(before);
        if (!definition.active() && AttributeValueValidator.requiresActiveDefinition(previous,desired)) {
            throw CatalogException.conflict("INACTIVE_ATTRIBUTE");
        }
        return selections.validate(item.company(),config.attributeId(),previous,desired)
                .chain(() -> persist(item,config.attributeId(),before,desired));
    }
    private Uni<StoredAttributeValue> persist(CatalogItem item,UUID attributeId,StoredAttributeValue before,AttributeValue desired) {
        var after=StoredAttributeValue.change(attributeId,before,desired,context.actor(),clock.now());
        return repository.apply(item.company(),item.id(),before,after)
                .call(() -> emit(item.id(),attributeId,before,after)).replaceWith(after);
    }
    private Uni<Void> emit(UUID itemId,UUID attributeId,StoredAttributeValue before,StoredAttributeValue after) {
        var payload=new LinkedHashMap<String,Object>();payload.put("attributeId",attributeId);
        payload.put("before",snapshot(before));payload.put("after",snapshot(after));
        return outbox.emit(new EventChange(itemId,"ITEM",EventType.ITEM_ATTRIBUTE_VALUES_CHANGED,payload));
    }
    private Map<String,Object> snapshot(StoredAttributeValue stored) {
        if (stored==null) return null;
        return Map.of("type",stored.value().type(),"value",stored.value().wireValue());
    }
}
