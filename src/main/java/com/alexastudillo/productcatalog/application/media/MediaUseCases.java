package com.alexastudillo.productcatalog.application.media;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.application.variant.VariantRepository;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.media.*;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class MediaUseCases {
    @Inject MediaRepository repository;
    @Inject CatalogItemRepository items;
    @Inject VariantRepository variants;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;

    public Uni<CatalogMedia> create(CompanyId company,UUID item,UUID variant,MediaDetails details) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,item).chain(() -> lockVariant(company,item,variant))
                .chain(ids::next).map(id -> CatalogMedia.create(id,company,item,variant,details,context.actor(),clock.now()))
                .chain(repository::insert).call(value -> emit(value,EventType.MEDIA_CREATED,null,value)));
    }
    public Uni<CatalogMedia> find(CompanyId company,UUID item,UUID id) {
        access.requireCompany(company);return transactions.read(() -> require(company,item,id));
    }
    public Uni<PageResult<CatalogMedia>> list(CompanyId company,UUID item,UUID variant,PageRequest page) {
        access.requireCompany(company);
        return transactions.read(() -> requireParent(company,item,variant).chain(() -> repository.list(company,item,variant,page)));
    }
    public Uni<List<CatalogMedia>> preview(CompanyId company,UUID item,UUID variant) {
        access.requireCompany(company);
        return transactions.read(() -> requireParent(company,item,variant).chain(() -> repository.preview(company,item,variant)));
    }
    public Uni<CatalogMedia> patch(CompanyId company,UUID item,UUID id,MediaPatch patch) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,item).chain(() -> require(company,item,id))
                .chain(original -> lockVariant(company,item,original.variantId()).chain(() -> {
                    var changed=original.update(patch.apply(original.details()),context.actor(),clock.now());
                    if(changed==original) return Uni.createFrom().item(original);
                    return repository.update(changed).call(value -> emit(value,EventType.MEDIA_UPDATED,original,value));
                })));
    }
    public Uni<Void> delete(CompanyId company,UUID item,UUID id) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,item).chain(() -> repository.find(company,item,id)).chain(value -> {
            if(value.isEmpty()) return Uni.createFrom().voidItem();
            var original=value.get();
            return lockVariant(company,item,original.variantId()).chain(() -> repository.remove(company,item,id))
                    .call(() -> emit(original,EventType.MEDIA_REMOVED,original,null));
        }));
    }
    public Uni<List<CatalogMedia>> reorder(CompanyId company,UUID item,List<UUID> requested) {
        access.requireCompany(company);
        return transactions.write(() -> lockItem(company,item).chain(() -> repository.forReorder(company,item))
                .chain(before -> reorderLocked(company,item,before,requested)));
    }
    private Uni<List<CatalogMedia>> reorderLocked(CompanyId company,UUID item,List<CatalogMedia> before,List<UUID> requested) {
        if(before.size()>MediaOrder.MAX_ITEMS) throw CatalogException.conflict("MEDIA_ORDER_LIMIT");
        var byId=new HashMap<UUID,CatalogMedia>();before.forEach(value -> byId.put(value.id(),value));
        MediaOrder.validate(byId.keySet(),requested);
        var now=clock.now();var actor=context.actor();var changes=new ArrayList<CatalogMedia>();
        var after=new ArrayList<CatalogMedia>();
        for(int index=0;index<requested.size();index++) {
            var original=byId.get(requested.get(index));var value=original.reorder(index,actor,now);
            if(value!=original) changes.add(value);
            after.add(value);
        }
        if(changes.isEmpty()) return Uni.createFrom().item(List.copyOf(after));
        return lockChangedVariants(company,item,changes).chain(() -> Multi.createFrom().iterable(changes)
                .onItem().transformToUniAndConcatenate(repository::update).collect().asList())
                .call(() -> outbox.emit(new EventChange(item,"ITEM",EventType.ITEM_MEDIA_REORDERED,
                        Map.of("before",orderSnapshot(before),"after",orderSnapshot(after))))).replaceWith(List.copyOf(after));
    }
    private Uni<Void> lockChangedVariants(CompanyId company,UUID item,List<CatalogMedia> changes) {
        var ids=new TreeSet<UUID>();changes.stream().map(CatalogMedia::variantId).filter(Objects::nonNull).forEach(ids::add);
        return Multi.createFrom().iterable(ids).onItem().transformToUniAndConcatenate(id -> lockVariant(company,item,id).replaceWith(id))
                .collect().asList().replaceWithVoid();
    }
    private Uni<Void> lockItem(CompanyId company,UUID item) {
        return items.lock(company,item).invoke(value -> {
            if(value.orElseThrow(CatalogException::notFound).status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
        }).replaceWithVoid();
    }
    private Uni<Void> lockVariant(CompanyId company,UUID item,UUID variant) {
        if(variant==null) return Uni.createFrom().voidItem();
        return variants.lock(company,item,variant).invoke(value -> {
            if(value.orElseThrow(CatalogException::notFound).status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("VARIANT_ARCHIVED");
        }).replaceWithVoid();
    }
    private Uni<Void> requireParent(CompanyId company,UUID item,UUID variant) {
        return items.find(company,item).chain(value -> {
            if(value.isEmpty()) throw CatalogException.notFound();
            if(variant==null) return Uni.createFrom().voidItem();
            return variants.find(company,item,variant).invoke(found -> { if(found.isEmpty()) throw CatalogException.notFound(); }).replaceWithVoid();
        });
    }
    private Uni<CatalogMedia> require(CompanyId company,UUID item,UUID id) {
        return repository.find(company,item,id).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<Void> emit(CatalogMedia value,EventType type,CatalogMedia before,CatalogMedia after) {
        var payload=new LinkedHashMap<String,Object>();payload.put("itemId",value.itemId());payload.put("variantId",value.variantId());
        payload.put("before",snapshot(before));payload.put("after",snapshot(after));
        return outbox.emit(new EventChange(value.id(),"MEDIA",type,payload));
    }
    private Map<String,Object> snapshot(CatalogMedia value) {
        if(value==null) return null;
        var result=new LinkedHashMap<String,Object>();result.put("mediaReference",value.details().mediaReference());
        result.put("altText",value.details().altText());result.put("sortOrder",value.details().sortOrder());return result;
    }
    private List<Map<String,Object>> orderSnapshot(List<CatalogMedia> values) {
        return values.stream().map(value -> Map.<String,Object>of("mediaId",value.id(),"sortOrder",value.details().sortOrder())).toList();
    }
}
