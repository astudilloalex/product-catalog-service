package com.alexastudillo.productcatalog.infrastructure.value;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.value.ItemValueRepository;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class PanacheItemValueRepository implements ItemValueRepository {
    private static final String ITEM="companyId = ?1 and itemId = ?2";
    private static final String ATTRIBUTE=ITEM+" and attributeId = ?3";
    @Inject ItemScalarValuePanache scalar;
    @Inject ItemSelectedOptionPanache selected;

    public Uni<List<StoredAttributeValue>> values(CompanyId company,UUID item) {
        return scalar.find(ITEM,company.value(),item).list().chain(scalars ->
                selected.find(ITEM,Sort.by("attributeId").and("optionId"),company.value(),item).list()
                        .map(options -> merge(scalars,options)));
    }
    public Uni<Optional<StoredAttributeValue>> value(CompanyId company,UUID item,UUID attribute) {
        return scalar.find(ATTRIBUTE,company.value(),item,attribute).firstResult().chain(row ->
                selected.find(ATTRIBUTE,Sort.by("optionId"),company.value(),item,attribute).list()
                        .map(options -> merge(row==null?List.of():List.of(row),options).stream().findFirst()));
    }
    private List<StoredAttributeValue> merge(List<ItemScalarValueEntity> scalars,List<ItemSelectedOptionEntity> options) {
        var results=new TreeMap<UUID,StoredAttributeValue>();
        scalars.forEach(row -> results.put(row.attributeId,row.toDomain()));
        var grouped=new TreeMap<UUID,List<SelectionAudit>>();
        options.forEach(row -> grouped.computeIfAbsent(row.attributeId,key -> new ArrayList<>()).add(row.toDomain()));
        grouped.forEach((attribute,values) -> {
            if (results.containsKey(attribute)) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
            var selection=AttributeValue.MultiSelect.from(values.stream().map(SelectionAudit::optionId).toList());
            results.put(attribute,new StoredAttributeValue(attribute,selection,null,values));
        });
        return List.copyOf(results.values());
    }
    public Uni<Void> apply(CompanyId company,UUID item,StoredAttributeValue before,StoredAttributeValue after) {
        if (before==null && after==null) return Uni.createFrom().voidItem();
        if (isMulti(before) || isMulti(after)) return writeSelections(company,item,before,after);
        if (after==null) return scalar.delete(ATTRIBUTE,company.value(),item,before.attributeId()).replaceWithVoid();
        if (before==null) return scalar.persistAndFlush(ItemScalarValueEntity.from(company,item,after)).replaceWithVoid();
        return scalar.find(ATTRIBUTE,company.value(),item,after.attributeId()).firstResult().chain(row -> {
            if (row==null) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
            row.apply(after);return scalar.flush();
        });
    }
    private boolean isMulti(StoredAttributeValue value) { return value!=null && value.value() instanceof AttributeValue.MultiSelect; }
    private Uni<Void> writeSelections(CompanyId company,UUID item,StoredAttributeValue before,StoredAttributeValue after) {
        if ((before!=null && !isMulti(before)) || (after!=null && !isMulti(after))) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
        var attribute=after==null?before.attributeId():after.attributeId();
        var oldIds=before==null?Set.<UUID>of():AttributeValueValidator.options(before.value());
        var newIds=after==null?Set.<UUID>of():AttributeValueValidator.options(after.value());
        var removals=oldIds.stream().filter(id -> !newIds.contains(id)).toList();
        var additions=after==null?List.<SelectionAudit>of():after.selections().stream().filter(audit -> !oldIds.contains(audit.optionId())).toList();
        return Multi.createFrom().iterable(removals).onItem().transformToUniAndConcatenate(id ->
                selected.delete(ATTRIBUTE+" and optionId = ?4",company.value(),item,attribute,id).replaceWith(id))
                .collect().asList().chain(() -> Multi.createFrom().iterable(additions).onItem().transformToUniAndConcatenate(audit ->
                        selected.persistAndFlush(ItemSelectedOptionEntity.from(company,item,attribute,audit))).collect().asList()).replaceWithVoid();
    }
}
