package com.alexastudillo.productcatalog.infrastructure.variant;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.variant.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class PanacheVariantValueRepository implements VariantValueRepository {
    private static final String VARIANT="companyId = ?1 and itemId = ?2 and variantId = ?3";
    private static final String ATTRIBUTE=VARIANT+" and attributeId = ?4";
    @Inject VariantScalarValuePanache scalar;
    @Inject VariantSelectedOptionPanache selected;
    public Uni<List<StoredAttributeValue>> values(VariantValueKey key) {
        return scalar.find(VARIANT,Sort.by("attributeId"),key.company().value(),key.itemId(),key.variantId()).list()
                .chain(scalars -> selected.find(VARIANT,Sort.by("attributeId").and("optionId"),key.company().value(),key.itemId(),key.variantId()).list()
                        .map(options -> merge(scalars,options)));
    }
    public Uni<Optional<StoredAttributeValue>> value(VariantValueKey key,UUID attributeId) {
        return scalar.find(ATTRIBUTE,key.company().value(),key.itemId(),key.variantId(),attributeId).firstResult()
                .chain(row -> selected.find(ATTRIBUTE,Sort.by("optionId"),key.company().value(),key.itemId(),key.variantId(),attributeId).list()
                        .map(options -> merge(row==null?List.of():List.of(row),options).stream().findFirst()));
    }
    private List<StoredAttributeValue> merge(List<VariantScalarValueEntity> scalars,List<VariantSelectedOptionEntity> options) {
        var results=new TreeMap<UUID,StoredAttributeValue>();
        scalars.forEach(row -> results.put(row.attributeId,row.toDomain()));
        var grouped=new TreeMap<UUID,List<SelectionAudit>>();
        options.forEach(row -> grouped.computeIfAbsent(row.attributeId,ignored -> new ArrayList<>()).add(row.toDomain()));
        grouped.forEach((attribute,values) -> {
            if(results.containsKey(attribute)) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
            var selection=AttributeValue.MultiSelect.from(values.stream().map(SelectionAudit::optionId).toList());
            results.put(attribute,new StoredAttributeValue(attribute,selection,null,values));
        });
        return List.copyOf(results.values());
    }
    public Uni<Void> apply(VariantValueKey key,StoredAttributeValue before,StoredAttributeValue after) {
        if (before==null && after==null) return Uni.createFrom().voidItem();
        if (isMulti(before) || isMulti(after)) return writeSelections(key,before,after);
        if (after==null) return scalar.delete(ATTRIBUTE,key.company().value(),key.itemId(),key.variantId(),before.attributeId()).replaceWithVoid();
        if (before==null) return scalar.persistAndFlush(VariantScalarValueEntity.from(key,after)).replaceWithVoid();
        return scalar.find(ATTRIBUTE,key.company().value(),key.itemId(),key.variantId(),after.attributeId()).firstResult().chain(row -> {
            if (row==null) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
            row.apply(after);return scalar.flush();
        });
    }
    private boolean isMulti(StoredAttributeValue value) { return value!=null && value.value() instanceof AttributeValue.MultiSelect; }
    private Uni<Void> writeSelections(VariantValueKey key,StoredAttributeValue before,StoredAttributeValue after) {
        if ((before!=null && !isMulti(before)) || (after!=null && !isMulti(after))) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
        var attribute=after==null?before.attributeId():after.attributeId();
        var oldIds=before==null?Set.<UUID>of():AttributeValueValidator.options(before.value());
        var newIds=after==null?Set.<UUID>of():AttributeValueValidator.options(after.value());
        var removals=oldIds.stream().filter(id -> !newIds.contains(id)).toList();
        var additions=after==null?List.<SelectionAudit>of():after.selections().stream().filter(audit -> !oldIds.contains(audit.optionId())).toList();
        return Multi.createFrom().iterable(removals).onItem().transformToUniAndConcatenate(id ->
                selected.delete(ATTRIBUTE+" and optionId = ?5",key.company().value(),key.itemId(),key.variantId(),attribute,id).replaceWith(id))
                .collect().asList().chain(() -> Multi.createFrom().iterable(additions).onItem().transformToUniAndConcatenate(audit ->
                        selected.persistAndFlush(VariantSelectedOptionEntity.from(key,attribute,audit))).collect().asList()).replaceWithVoid();
    }
}
