package com.alexastudillo.productcatalog.application.lifecycle;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.brand.ItemBrandRepository;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.application.variant.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import com.alexastudillo.productcatalog.domain.lifecycle.*;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class LifecycleUseCases {
    @Inject CatalogItemRepository items;
    @Inject VariantRepository variants;
    @Inject AttributeRepository attributes;
    @Inject ItemBrandRepository brands;
    @Inject ActivationValidator activation;
    @Inject PresentationReferences references;
    @Inject TransactionPort transactions;
    @Inject CompanyAccessPort access;
    @Inject RequestContext context;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    public Uni<CatalogItem> item(CompanyId company,UUID itemId,CatalogStatus target) {
        access.requireCompany(company);
        var preflight=target==CatalogStatus.ACTIVE?itemActivationUnits(company,itemId):Uni.createFrom().item(Set.<String>of());
        return preflight.call(references::validate).chain(validated -> transactions.write(() ->
                lockItem(company,itemId).chain(current -> changeItem(current,target,validated))));
    }
    private Uni<Set<String>> itemActivationUnits(CompanyId company,UUID itemId) {
        return transactions.read(() -> items.find(company,itemId).chain(value -> {
            var item=value.orElseThrow(CatalogException::notFound);
            LifecycleRules.requireTransition(item.status(),CatalogStatus.ACTIVE);
            if(item.status()==CatalogStatus.ACTIVE) return Uni.createFrom().item(Set.<String>of());
            return variants.activeVariants(company,itemId,false).map(active -> {
                ActivationRules.requireActiveVariantCount(active.size());return unitCodes(active);
            });
        }));
    }
    private Uni<CatalogItem> changeItem(CatalogItem current,CatalogStatus target,Set<String> validated) {
        LifecycleRules.requireTransition(current.status(),target);
        if(current.status()==target) return Uni.createFrom().item(current);
        if(target!=CatalogStatus.ACTIVE) return saveItem(current,target);
        return variants.activeVariants(current.company(),current.id(),true).chain(active -> {
            ActivationRules.requireActiveVariantCount(active.size());
            requireValidated(validated,unitCodes(active));
            return activation.item(current,active).chain(() -> saveItem(current,target));
        });
    }
    private Uni<CatalogItem> saveItem(CatalogItem current,CatalogStatus target) {
        var changed=current.changeStatus(target,context.actor(),clock.now());
        return items.update(changed).call(value -> outbox.emit(new EventChange(value.id(),"ITEM",EventType.ITEM_STATUS_CHANGED,
                Map.of("before",current.status(),"after",target))));
    }

    public Uni<VariantView> variant(VariantValueKey key,CatalogStatus target) {
        access.requireCompany(key.company());
        var preflight=target==CatalogStatus.ACTIVE?variantActivationUnits(key):Uni.createFrom().item(Set.<String>of());
        return preflight.call(references::validate).chain(validated -> transactions.write(() ->
                lockItem(key.company(),key.itemId()).chain(parent -> {
                    requireMutableParent(parent);
                    return variants.lock(key.company(),key.itemId(),key.variantId()).chain(value ->
                            changeVariant(parent,value.orElseThrow(CatalogException::notFound),target,validated))
                            .chain(variant -> view(parent,variant));
                })));
    }
    private Uni<Set<String>> variantActivationUnits(VariantValueKey key) {
        return transactions.read(() -> items.find(key.company(),key.itemId()).invoke(value ->
                requireMutableParent(value.orElseThrow(CatalogException::notFound)))
                .chain(() -> variants.find(key.company(),key.itemId(),key.variantId())).map(value -> {
                    var variant=value.orElseThrow(CatalogException::notFound);
                    LifecycleRules.requireTransition(variant.status(),CatalogStatus.ACTIVE);
                    return variant.status()==CatalogStatus.ACTIVE?Set.<String>of():references.codes(variant.details());
                }));
    }
    private Uni<CatalogVariant> changeVariant(CatalogItem parent,CatalogVariant current,CatalogStatus target,Set<String> validated) {
        LifecycleRules.requireTransition(current.status(),target);
        if(current.status()==target) return Uni.createFrom().item(current);
        if(target==CatalogStatus.ACTIVE) {
            requireValidated(validated,references.codes(current.details()));
            return activation.variant(current).chain(() -> saveVariant(current,target));
        }
        return variants.activeCount(parent.company(),parent.id()).chain(count -> {
            LifecycleRules.preventLastActiveVariant(parent.status(),current.status(),target,count);
            return saveVariant(current,target);
        });
    }
    private Uni<CatalogVariant> saveVariant(CatalogVariant current,CatalogStatus target) {
        var changed=current.changeStatus(target,context.actor(),clock.now());
        return variants.update(changed).call(value -> outbox.emit(new EventChange(value.id(),"VARIANT",EventType.VARIANT_STATUS_CHANGED,
                Map.of("itemId",value.itemId(),"before",current.status(),"after",target))));
    }
    private Uni<CatalogItem> lockItem(CompanyId company,UUID itemId) {
        return attributes.lockCatalog(company).chain(() -> items.lock(company,itemId)).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private void requireMutableParent(CatalogItem parent) {
        if(parent.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
    }
    private Set<String> unitCodes(List<CatalogVariant> active) {
        var result=new TreeSet<String>();active.forEach(variant -> result.addAll(references.codes(variant.details())));return result;
    }
    private void requireValidated(Set<String> validated,Set<String> required) {
        if(!validated.containsAll(required)) throw CatalogException.conflict("ACTIVATION_CHANGED_RETRY");
    }
    private Uni<VariantView> view(CatalogItem parent,CatalogVariant variant) {
        return brands.links(parent.company(),parent.id()).map(links -> new VariantView(variant,
                links.stream().map(link -> link.brandId()).distinct().toList(),LifecycleRules.effectiveAvailability(parent.status(),variant.status())));
    }
}
