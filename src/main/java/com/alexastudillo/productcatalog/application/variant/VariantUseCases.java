package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.AttributeRepository;
import com.alexastudillo.productcatalog.application.brand.ItemBrandRepository;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import com.alexastudillo.productcatalog.domain.item.CatalogItem;
import com.alexastudillo.productcatalog.domain.variant.*;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class VariantUseCases {
    @Inject VariantRepository repository;
    @Inject CatalogItemRepository items;
    @Inject ItemBrandRepository brands;
    @Inject AttributeRepository attributes;
    @Inject VariantAxisService axes;
    @Inject MeasurementReferencePort measurement;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;

    public Uni<VariantView> create(CompanyId company,UUID itemId,CreateVariantCommand command) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,itemId).map(this::mutableItem))
                .chain(() -> validateUnits(unitCodes(command.details())))
                .chain(() -> transactions.write(() -> lockItem(company,itemId)
                        .chain(() -> axes.validateCreation(company,itemId,command.axes()))
                        .chain(ids::next)
                        .map(id -> CatalogVariant.create(id,company,itemId,command.details(),command.axes(),context.actor(),clock.now()))
                        .chain(repository::insert)
                        .call(variant -> axes.writeCreation(VariantValueKey.from(variant),command.axes()))
                        .call(variant -> emit(variant,EventType.VARIANT_CREATED,null,command.axes()))
                        .chain(this::view)));
    }
    public Uni<VariantView> find(CompanyId company,UUID itemId,UUID variantId) {
        access.requireCompany(company);
        return transactions.read(() -> repository.find(company,itemId,variantId).map(this::require).chain(this::view));
    }
    public Uni<VariantView> findBySku(CompanyId company,String sku) {
        access.requireCompany(company);
        return transactions.read(() -> repository.findBySku(company,CodePolicy.normalize(sku,100)).map(this::require).chain(this::view));
    }
    public Uni<PageResult<VariantView>> list(CompanyId company,UUID itemId,VariantRepository.Filters filters,PageRequest page) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,itemId).chain(item -> {
            if (item.isEmpty()) throw CatalogException.notFound();
            return repository.list(company,itemId,filters,page).chain(result -> brandIds(company,itemId).map(ids ->
                    new PageResult<>(result.items().stream().map(variant -> new VariantView(variant,ids)).toList(),
                            result.page(),result.limit(),result.total())));
        }));
    }

    public Uni<VariantView> patch(CompanyId company,UUID itemId,UUID variantId,VariantPatch patch) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,itemId).map(this::mutableItem)
                .chain(() -> repository.find(company,itemId,variantId).map(this::require))
                .map(current -> plannedUnits(current,patch)))
                .call(this::validateUnits)
                .chain(validated -> transactions.write(() -> lockItem(company,itemId).chain(() ->
                        repository.lock(company,itemId,variantId).map(this::require))
                        .chain(current -> applyPatch(current,patch,validated)).chain(this::view)));
    }
    private Set<String> plannedUnits(CatalogVariant current,VariantPatch patch) {
        var proposed=patch.apply(current.details());current.validateUpdate(proposed);
        return current.details().samePresentation(proposed)?Set.of():unitCodes(proposed);
    }
    private Uni<CatalogVariant> applyPatch(CatalogVariant current,VariantPatch patch,Set<String> validated) {
        var desired=patch.apply(current.details());current.validateUpdate(desired);
        if (desired.equals(current.details())) return Uni.createFrom().item(current);
        if (current.details().samePresentation(desired)) return savePatch(current,desired,Map.of());
        if (!validated.containsAll(unitCodes(desired))) throw CatalogException.conflict("VARIANT_CHANGED_RETRY");
        return axes.currentAxes(VariantValueKey.from(current)).chain(values -> savePatch(current,desired,values));
    }
    private Uni<CatalogVariant> savePatch(CatalogVariant original,VariantDetails details,Map<UUID,AttributeValue> axisValues) {
        var changed=original.update(details,axisValues,context.actor(),clock.now());
        return repository.update(changed).call(value -> emit(value,EventType.VARIANT_UPDATED,original,axisValues));
    }
    private Uni<CatalogItem> lockItem(CompanyId company,UUID itemId) {
        return attributes.lockCatalog(company).chain(() -> items.lock(company,itemId)).map(this::mutableItem);
    }
    private CatalogItem mutableItem(Optional<CatalogItem> value) {
        var item=value.orElseThrow(CatalogException::notFound);
        if (item.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
        return item;
    }
    private CatalogVariant require(Optional<CatalogVariant> value) { return value.orElseThrow(CatalogException::notFound); }
    private Set<String> unitCodes(VariantDetails details) {
        var values=new TreeSet<String>();values.add(details.unitOfMeasureCode());
        if (details.contentUnitOfMeasureCode()!=null) values.add(details.contentUnitOfMeasureCode());
        return values;
    }
    private Uni<Void> validateUnits(Set<String> codes) {
        return Multi.createFrom().iterable(codes).onItem().transformToUniAndConcatenate(code ->
                measurement.requireActiveUnit(code).invoke(unit -> {
                    if (!code.equals(unit.code())) throw new CatalogException(CatalogException.Kind.BAD_DEPENDENCY,"INVALID_MEASUREMENT_RESPONSE");
                })).collect().asList().replaceWithVoid();
    }
    private Uni<List<UUID>> brandIds(CompanyId company,UUID itemId) {
        return brands.links(company,itemId).map(links -> links.stream().map(link -> link.brandId()).distinct().toList());
    }
    private Uni<VariantView> view(CatalogVariant variant) {
        return brandIds(variant.company(),variant.itemId()).map(ids -> new VariantView(variant,ids));
    }
    private Uni<Void> emit(CatalogVariant value,EventType type,CatalogVariant before,Map<UUID,AttributeValue> axisValues) {
        var payload=new LinkedHashMap<String,Object>();payload.put("itemId",value.itemId());
        payload.put("before",snapshot(before));payload.put("after",snapshot(value));
        if (!axisValues.isEmpty()) payload.put("axisValues",axisValues.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).map(entry -> Map.of("attributeId",entry.getKey(),"type",entry.getValue().type(),
                        "value",entry.getValue().wireValue())).toList());
        return outbox.emit(new EventChange(value.id(),"VARIANT",type,payload));
    }
    private Map<String,Object> snapshot(CatalogVariant value) {
        if (value==null) return null;
        var d=value.details();var payload=new LinkedHashMap<String,Object>();
        payload.put("sku",d.sku());payload.put("name",d.name());payload.put("unitOfMeasureCode",d.unitOfMeasureCode());
        payload.put("contentQuantity",d.contentQuantity());payload.put("contentUnitOfMeasureCode",d.contentUnitOfMeasureCode());
        payload.put("status",value.status());return payload;
    }
}
