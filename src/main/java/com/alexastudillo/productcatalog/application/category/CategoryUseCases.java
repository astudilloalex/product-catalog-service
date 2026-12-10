package com.alexastudillo.productcatalog.application.category;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.category.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class CategoryUseCases {
    @Inject CategoryRepository repository;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;

    public Uni<CatalogCategory> create(CompanyId company,CategoryDetails details) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockHierarchy(company).chain(ids::next)
                .map(id -> CatalogCategory.create(id,company,details,context.actor(),clock.now()))
                .call(category -> validateParent(category,0))
                .chain(repository::insert)
                .call(category -> emit(category,EventType.CATEGORY_CREATED,Map.of("after",snapshot(category)))));
    }
    public Uni<CatalogCategory> find(CompanyId company,UUID id) {
        access.requireCompany(company);
        return transactions.read(() -> require(company,id));
    }
    public Uni<PageResult<CatalogCategory>> list(CompanyId company,CategoryRepository.Filters filters,PageRequest page) {
        access.requireCompany(company);
        return transactions.read(() -> repository.list(company,filters,page));
    }
    public Uni<List<CategoryTreeNode>> tree(CompanyId company,UUID id) {
        access.requireCompany(company);
        return transactions.read(() -> repository.tree(company,id).map(nodes -> {
            if (nodes.isEmpty()) throw CatalogException.notFound();
            return nodes;
        }));
    }
    public Uni<CatalogCategory> update(CompanyId company,UUID id,CategoryPatch patch) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockHierarchy(company).chain(() -> require(company,id))
                .chain(original -> updateDetails(original,patch)));
    }
    private Uni<CatalogCategory> updateDetails(CatalogCategory original,CategoryPatch patch) {
        var changed = original.update(patch.apply(original.details()),context.actor(),clock.now());
        if (changed==original) return Uni.createFrom().item(original);
        var validation = Objects.equals(original.details().parentId(),changed.details().parentId())
                ? Uni.createFrom().voidItem()
                : repository.subtreeDepth(original.company(),original.id()).chain(depth -> validateParent(changed,depth));
        return validation.chain(() -> save(original,changed,EventType.CATEGORY_UPDATED));
    }
    public Uni<CatalogCategory> setActive(CompanyId company,UUID id,boolean active) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lockHierarchy(company).chain(() -> require(company,id))
                .chain(original -> save(original,original.changeActive(active,context.actor(),clock.now()),EventType.CATEGORY_STATUS_CHANGED)));
    }
    private Uni<CatalogCategory> save(CatalogCategory original,CatalogCategory changed,EventType type) {
        if (changed==original) return Uni.createFrom().item(original);
        return repository.update(changed).call(value -> emit(value,type,Map.of("before",snapshot(original),"after",snapshot(value))));
    }
    private Uni<Void> validateParent(CatalogCategory category,int subtreeDepth) {
        var parent = category.details().parentId();
        if (parent==null) return Uni.createFrom().voidItem();
        return require(category.company(),parent).chain(existing -> {
            if (!existing.active()) throw CatalogException.conflict("INACTIVE_CATEGORY_PARENT");
            return repository.ancestors(category.company(),parent);
        }).invoke(ancestors -> CategoryHierarchy.validateMove(category.id(),ancestors,subtreeDepth)).replaceWithVoid();
    }
    private Uni<CatalogCategory> require(CompanyId company,UUID id) {
        return repository.find(company,id).map(value -> value.orElseThrow(CatalogException::notFound));
    }
    private Uni<Void> emit(CatalogCategory category,EventType type,Map<String,Object> payload) {
        return outbox.emit(new EventChange(category.id(),"CATEGORY",type,payload));
    }
    private Map<String,Object> snapshot(CatalogCategory category) {
        var result = new LinkedHashMap<String,Object>();
        result.put("code",category.details().code()); result.put("name",category.details().name());
        result.put("description",category.details().description()); result.put("parentId",category.details().parentId());
        result.put("sortOrder",category.details().sortOrder()); result.put("isActive",category.active());
        return result;
    }
}
