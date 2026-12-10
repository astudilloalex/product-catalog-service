package com.alexastudillo.productcatalog.application.barcode;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.brand.ItemBrandRepository;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.application.variant.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.barcode.*;
import com.alexastudillo.productcatalog.domain.lifecycle.LifecycleRules;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class BarcodeUseCases {
    @Inject BarcodeRepository repository;
    @Inject CatalogItemRepository items;
    @Inject VariantRepository variants;
    @Inject ItemBrandRepository brands;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    public Uni<CatalogBarcode> create(VariantValueKey key,BarcodeIdentity identity) {
        access.requireCompany(key.company());
        return transactions.write(() -> lock(key).chain(ids::next)
                .map(id -> CatalogBarcode.create(id,key.company(),key.variantId(),identity,context.actor(),clock.now()))
                .chain(repository::insert).call(value -> emit(key,value,EventType.BARCODE_CREATED,null)));
    }
    public Uni<CatalogBarcode> find(VariantValueKey key,UUID id) {
        access.requireCompany(key.company());
        return transactions.read(() -> requireVariant(key).chain(() -> require(key,id)));
    }
    public Uni<PageResult<CatalogBarcode>> list(VariantValueKey key,BarcodeRepository.Filters filters,PageRequest page) {
        access.requireCompany(key.company());
        return transactions.read(() -> requireVariant(key).chain(() -> repository.list(key.company(),key.variantId(),filters,page)));
    }
    public Uni<CatalogBarcode> setActive(VariantValueKey key,UUID id,Boolean desired) {
        access.requireCompany(key.company());
        return transactions.write(() -> lock(key).chain(() -> require(key,id)).chain(original -> {
            if(desired==null || original.active()==desired) return Uni.createFrom().item(original);
            var changed=original.changeActive(desired,context.actor(),clock.now());
            return repository.update(changed).call(value -> emit(key,value,EventType.BARCODE_STATUS_CHANGED,original));
        }));
    }
    public Uni<VariantView> lookup(CompanyId company,String raw,BarcodeType type,boolean includeInactive) {
        access.requireCompany(company);
        var candidates=BarcodeIdentity.candidates(raw,type);
        return transactions.read(() -> repository.lookup(company,candidates,includeInactive).chain(values -> {
            if(values.isEmpty()) throw CatalogException.notFound();
            if(values.size()>1) throw CatalogException.conflict("AMBIGUOUS_BARCODE");
            return variants.findCompanyVariant(company,values.getFirst().variantId()).map(value -> value.orElseThrow(CatalogException::notFound));
        }).chain(this::view));
    }
    private Uni<CatalogVariant> lock(VariantValueKey key) {
        return items.lock(key.company(),key.itemId()).chain(value -> {
            if(value.orElseThrow(CatalogException::notFound).status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
            return variants.lock(key.company(),key.itemId(),key.variantId());
        }).map(value -> {
            var variant=value.orElseThrow(CatalogException::notFound);
            if(variant.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("VARIANT_ARCHIVED");
            return variant;
        });
    }
    private Uni<CatalogVariant> requireVariant(VariantValueKey key) {
        return variants.find(key.company(),key.itemId(),key.variantId()).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<CatalogBarcode> require(VariantValueKey key,UUID id) {
        return repository.find(key.company(),key.variantId(),id).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<VariantView> view(CatalogVariant variant) {
        return items.find(variant.company(),variant.itemId()).chain(item -> brands.links(variant.company(),variant.itemId()).map(links ->
                new VariantView(variant,links.stream().map(link -> link.brandId()).distinct().toList(),
                        LifecycleRules.effectiveAvailability(item.orElseThrow(CatalogException::notFound).status(),variant.status()))));
    }
    private Uni<Void> emit(VariantValueKey key,CatalogBarcode value,EventType type,CatalogBarcode before) {
        var payload=new LinkedHashMap<String,Object>();payload.put("itemId",key.itemId());payload.put("variantId",key.variantId());
        payload.put("before",snapshot(before));payload.put("after",snapshot(value));
        return outbox.emit(new EventChange(value.id(),"BARCODE",type,payload));
    }
    private Map<String,Object> snapshot(CatalogBarcode value) {
        return value==null?null:Map.of("barcode",value.identity().barcode(),"barcodeType",value.identity().type(),"isActive",value.active());
    }
}
