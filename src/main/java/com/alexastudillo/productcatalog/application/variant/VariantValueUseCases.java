package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationRepository;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.application.value.SelectionValidator;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import com.alexastudillo.productcatalog.domain.variant.*;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.*;

@ApplicationScoped
public class VariantValueUseCases {
    @Inject VariantValueRepository repository;
    @Inject VariantRepository variants;
    @Inject CatalogItemRepository items;
    @Inject ConfigurationRepository configurations;
    @Inject AttributeRepository attributes;
    @Inject SelectionValidator selections;
    @Inject TransactionPort transactions;
    @Inject CompanyAccessPort access;
    @Inject RequestContext context;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    private record MutationContext(CatalogVariant variant,Map<UUID,ItemAttributeConfiguration> configs,
                                   Map<UUID,StoredAttributeValue> current,String actor,Instant now) {}
    private record Change(UUID attributeId,StoredAttributeValue before,StoredAttributeValue after,boolean axis) {}

    public Uni<List<StoredAttributeValue>> list(VariantValueKey key) {
        access.requireCompany(key.company());
        return transactions.read(() -> variants.find(key.company(),key.itemId(),key.variantId()).chain(value -> {
            if(value.isEmpty()) throw CatalogException.notFound();
            return repository.values(key);
        }));
    }
    public Uni<StoredAttributeValue> set(VariantValueKey key,UUID attributeId,AttributeValue desired) {
        var requested=new LinkedHashMap<UUID,AttributeValue>();requested.put(attributeId,desired);
        return batch(key,requested).map(values -> values.stream().filter(value -> value.attributeId().equals(attributeId)).findFirst().orElse(null));
    }
    public Uni<List<StoredAttributeValue>> batch(VariantValueKey key,Map<UUID,AttributeValue> requested) {
        access.requireCompany(key.company());
        if(requested==null || requested.size()>1000 || requested.keySet().stream().anyMatch(Objects::isNull)) {
            throw CatalogException.invalid("INVALID_ATTRIBUTE_VALUE_BATCH");
        }
        var stable=Collections.unmodifiableMap(new TreeMap<>(requested));
        return transactions.write(() -> lock(key).chain(variant -> load(key,variant))
                .chain(state -> plan(state,stable).chain(changes -> persist(key,state,changes))));
    }
    private Uni<CatalogVariant> lock(VariantValueKey key) {
        return attributes.lockCatalog(key.company()).chain(() -> items.lock(key.company(),key.itemId()))
                .chain(item -> {
                    if(item.orElseThrow(CatalogException::notFound).status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
                    return variants.lock(key.company(),key.itemId(),key.variantId());
                }).map(value -> {
                    var variant=value.orElseThrow(CatalogException::notFound);
                    if(variant.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("VARIANT_ARCHIVED");
                    return variant;
                });
    }
    private Uni<MutationContext> load(VariantValueKey key,CatalogVariant variant) {
        return configurations.configurations(key.company(),key.itemId()).chain(configs -> repository.values(key).map(current -> {
            var configMap=new TreeMap<UUID,ItemAttributeConfiguration>();configs.forEach(value -> configMap.put(value.attributeId(),value));
            var currentMap=new TreeMap<UUID,StoredAttributeValue>();current.forEach(value -> currentMap.put(value.attributeId(),value));
            return new MutationContext(variant,configMap,currentMap,context.actor(),clock.now());
        }));
    }
    private Uni<List<Change>> plan(MutationContext state,Map<UUID,AttributeValue> requested) {
        return Multi.createFrom().iterable(requested.entrySet()).onItem().transformToUniAndConcatenate(entry ->
                planChange(state,entry.getKey(),entry.getValue())).collect().asList()
                .map(changes -> changes.stream().flatMap(Optional::stream).toList());
    }
    private Uni<Optional<Change>> planChange(MutationContext state,UUID id,AttributeValue requested) {
        var config=state.configs().get(id);
        if(config==null) throw CatalogException.notFound();
        var company=state.variant().company();
        return attributes.find(company,id).chain(value -> validateChange(state,config,value.orElseThrow(CatalogException::notFound),requested));
    }
    private Uni<Optional<Change>> validateChange(MutationContext state,ItemAttributeConfiguration config,AttributeDefinition definition,AttributeValue requested) {
        var before=state.current().get(config.attributeId());var previous=before==null?null:before.value();
        AttributeValueValidator.requireType(definition.details().dataType(),requested);
        AttributeValueValidator.requireType(definition.details().dataType(),previous);
        var desired=AttributeValueValidator.normalize(requested);
        VariantValueRules.validate(config.details(),state.variant().status(),previous,desired);
        if(Objects.equals(previous,desired)) return Uni.createFrom().item(Optional.empty());
        if(!definition.active() && AttributeValueValidator.requiresActiveDefinition(previous,desired)) throw CatalogException.conflict("INACTIVE_ATTRIBUTE");
        return selections.validate(state.variant().company(),config.attributeId(),previous,desired).map(ignored -> Optional.of(
                new Change(config.attributeId(),before,StoredAttributeValue.change(config.attributeId(),before,desired,state.actor(),state.now()),config.details().variantAxis())));
    }
    private Uni<List<StoredAttributeValue>> persist(VariantValueKey key,MutationContext state,List<Change> changes) {
        if(changes.isEmpty()) return Uni.createFrom().item(List.copyOf(state.current().values()));
        return updateIdentity(state,changes).chain(() -> Multi.createFrom().iterable(changes).onItem().transformToUniAndConcatenate(change ->
                repository.apply(key,change.before(),change.after()).replaceWith(change.attributeId())).collect().asList())
                .call(() -> emit(key,changes)).chain(() -> repository.values(key));
    }
    private Uni<Void> updateIdentity(MutationContext state,List<Change> changes) {
        if(changes.stream().noneMatch(Change::axis)) return Uni.createFrom().voidItem();
        var expected=new TreeSet<UUID>();state.configs().values().stream().filter(value -> value.details().variantAxis()).forEach(value -> expected.add(value.attributeId()));
        var original=new HashMap<UUID,AttributeValue>();state.current().forEach((id,value) -> original.put(id,value.value()));
        var requested=new HashMap<UUID,AttributeValue>();changes.forEach(change -> requested.put(change.attributeId(),change.after()==null?null:change.after().value()));
        var finalAxes=VariantValueRules.finalAxes(expected,original,requested);
        var changed=state.variant().updateAxes(finalAxes,state.actor(),state.now());
        return variants.update(changed).replaceWithVoid();
    }
    private Uni<Void> emit(VariantValueKey key,List<Change> changes) {
        var deltas=changes.stream().map(change -> {
            var payload=new LinkedHashMap<String,Object>();payload.put("attributeId",change.attributeId());
            payload.put("before",snapshot(change.before()));payload.put("after",snapshot(change.after()));return payload;
        }).toList();
        return outbox.emit(new EventChange(key.variantId(),"VARIANT",EventType.VARIANT_ATTRIBUTE_VALUES_CHANGED,
                Map.of("itemId",key.itemId(),"changes",deltas)));
    }
    private Map<String,Object> snapshot(StoredAttributeValue stored) {
        return stored==null?null:Map.of("type",stored.value().type(),"value",stored.value().wireValue());
    }
}
