package com.alexastudillo.productcatalog.application.brand;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.brand.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class BrandUseCases {
    @Inject BrandRepository repository;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;
    public Uni<CatalogBrand> create(CompanyId company,BrandDetails details) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockCatalog(company).chain(ids::next)
                .map(id -> CatalogBrand.create(id,company,details,context.actor(),clock.now())).chain(repository::insert)
                .call(brand -> emit(brand,EventType.BRAND_CREATED,Map.of("after",snapshot(brand)))));
    }
    public Uni<CatalogBrand> find(CompanyId company,UUID id) {
        access.requireCompany(company);
        return transactions.read(() -> require(company,id));
    }
    public Uni<PageResult<CatalogBrand>> list(CompanyId company,BrandRepository.Filters filters,PageRequest page) {
        access.requireCompany(company);
        return transactions.read(() -> repository.list(company,filters,page));
    }
    public Uni<CatalogBrand> update(CompanyId company,UUID id,BrandPatch patch) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockCatalog(company).chain(() -> require(company,id))
                .chain(original -> save(original,original.update(patch.apply(original.details()),context.actor(),clock.now()),EventType.BRAND_UPDATED)));
    }
    public Uni<CatalogBrand> setActive(CompanyId company,UUID id,boolean active) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockCatalog(company).chain(() -> require(company,id))
                .chain(original -> save(original,original.changeActive(active,context.actor(),clock.now()),EventType.BRAND_STATUS_CHANGED)));
    }
    private Uni<CatalogBrand> save(CatalogBrand original,CatalogBrand changed,EventType type) {
        if (original==changed) return Uni.createFrom().item(original);
        return repository.update(changed).call(brand -> emit(brand,type,Map.of("before",snapshot(original),"after",snapshot(brand))));
    }
    private Uni<CatalogBrand> require(CompanyId company,UUID id) {
        return repository.find(company,id).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<Void> emit(CatalogBrand brand,EventType type,Map<String,Object> payload) {
        return outbox.emit(new EventChange(brand.id(),"BRAND",type,payload));
    }
    private Map<String,Object> snapshot(CatalogBrand brand) {
        var value=new LinkedHashMap<String,Object>(); var details=brand.details();
        value.put("code",details.code());value.put("name",details.name());value.put("description",details.description());
        value.put("logoReference",details.logoReference());value.put("websiteUrl",details.websiteUrl());value.put("isActive",brand.active());
        return value;
    }
}
