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
public class AttributeUseCases {
    @Inject AttributeRepository repository;
    @Inject MeasurementReferencePort measurement;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;

    public Uni<AttributeDefinition> create(CompanyId company,AttributeDetails details) {
        access.requireCompany(company);
        return validateUnit(details.unitOfMeasureCode()).chain(() -> transactions.write(() ->
                repository.lockCatalog(company).chain(ids::next)
                        .map(id -> AttributeDefinition.create(id,company,details,context.actor(),clock.now()))
                        .chain(repository::insert).call(value -> emit(value,EventType.ATTRIBUTE_CREATED,Map.of("after",snapshot(value))))));
    }
    public Uni<AttributeDefinition> find(CompanyId company,UUID id) {
        access.requireCompany(company);return transactions.read(() -> require(company,id));
    }
    public Uni<PageResult<AttributeDefinition>> list(CompanyId company,AttributeRepository.Filters filters,PageRequest page) {
        access.requireCompany(company);return transactions.read(() -> repository.list(company,filters,page));
    }

    public Uni<AttributeDefinition> update(CompanyId company,UUID id,AttributePatch patch) {
        access.requireCompany(company);
        return transactions.read(() -> require(company,id).chain(original ->
                repository.references(company,id).map(refs -> plan(original,patch,refs))))
                .call(plan -> validateUnit(plan.unitToValidate()))
                .chain(plan -> transactions.write(() -> repository.lockCatalog(company).chain(() -> require(company,id))
                        .chain(current -> apply(current,patch,plan))));
    }
    private record UpdatePlan(String unitToValidate) {}
    private UpdatePlan plan(AttributeDefinition original,AttributePatch patch,AttributeRepository.References refs) {
        var changed=patch.apply(original.details());
        AttributeRules.validateChange(original.details(),changed,refs.configured(),refs.options());
        var unit=Objects.equals(original.details().unitOfMeasureCode(),changed.unitOfMeasureCode()) ? null : changed.unitOfMeasureCode();
        return new UpdatePlan(unit);
    }
    private Uni<AttributeDefinition> apply(AttributeDefinition current,AttributePatch patch,UpdatePlan validated) {
        var changed=current.update(patch.apply(current.details()),context.actor(),clock.now());
        if (changed==current) return Uni.createFrom().item(current);
        return repository.references(current.company(),current.id()).chain(refs -> {
            var required=plan(current,patch,refs).unitToValidate();
            if (required!=null && !required.equals(validated.unitToValidate())) throw CatalogException.conflict("ATTRIBUTE_CHANGED_RETRY");
            return save(current,changed,EventType.ATTRIBUTE_UPDATED);
        });
    }
    public Uni<AttributeDefinition> setActive(CompanyId company,UUID id,boolean active) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockCatalog(company).chain(() -> require(company,id))
                .chain(original -> save(original,original.changeActive(active,context.actor(),clock.now()),EventType.ATTRIBUTE_STATUS_CHANGED)));
    }
    private Uni<Void> validateUnit(String unit) {
        return unit==null ? Uni.createFrom().voidItem() : measurement.requireActiveUnit(unit).replaceWithVoid();
    }
    private Uni<AttributeDefinition> save(AttributeDefinition original,AttributeDefinition changed,EventType type) {
        if (original==changed) return Uni.createFrom().item(original);
        return repository.update(changed).call(value -> emit(value,type,Map.of("before",snapshot(original),"after",snapshot(value))));
    }
    private Uni<AttributeDefinition> require(CompanyId company,UUID id) {
        return repository.find(company,id).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<Void> emit(AttributeDefinition value,EventType type,Map<String,Object> payload) {
        return outbox.emit(new EventChange(value.id(),"ATTRIBUTE",type,payload));
    }
    private Map<String,Object> snapshot(AttributeDefinition value) {
        var result=new LinkedHashMap<String,Object>();var details=value.details();
        result.put("code",details.code());result.put("name",details.name());result.put("description",details.description());
        result.put("dataType",details.dataType());result.put("unitOfMeasureCode",details.unitOfMeasureCode());result.put("isActive",value.active());
        return result;
    }
}
