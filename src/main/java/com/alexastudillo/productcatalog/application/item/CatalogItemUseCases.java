package com.alexastudillo.productcatalog.application.item;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.item.*;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class CatalogItemUseCases {
    @Inject CatalogItemRepository repository;
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Inject Clock clock;
    @Inject RequestContext context;
    @Inject CompanyAccessPort access;
    @Inject OutboxPort outbox;

    public Uni<CatalogItem> create(CompanyId company, ItemDetails details) {
        access.requireCompany(company);
        return transactions.write(() -> ids.next()
                .map(id -> CatalogItem.create(id, company, details, context.actor(), clock.now()))
                .chain(repository::insert)
                .call(item -> outbox.emit(event(item, EventType.ITEM_CREATED, Map.of("after", snapshot(item))))));
    }

    public Uni<CatalogItem> find(CompanyId company, UUID id) {
        access.requireCompany(company);
        return transactions.read(() -> repository.find(company, id).map(this::require));
    }

    public Uni<PageResult<CatalogItem>> list(CompanyId company, ItemFilters filters, PageRequest page) {
        access.requireCompany(company);
        return transactions.read(() -> repository.list(company, filters, page));
    }

    public Uni<CatalogItem> update(CompanyId company, UUID id, ItemPatch patch) {
        access.requireCompany(company);
        return transactions.write(() -> repository.lock(company, id).map(this::require)
                .chain(item -> applyPatch(item, patch)));
    }

    private Uni<CatalogItem> applyPatch(CatalogItem original, ItemPatch patch) {
        var updated = original.update(patch.apply(original.details()), context.actor(), clock.now());
        if (updated == original) return Uni.createFrom().item(original);
        return repository.update(updated).call(item -> outbox.emit(event(item, EventType.ITEM_UPDATED,
                Map.of("before", snapshot(original), "after", snapshot(item)))));
    }

    private CatalogItem require(Optional<CatalogItem> item) { return item.orElseThrow(CatalogException::notFound); }
    private EventChange event(CatalogItem item, EventType type, Map<String,Object> payload) {
        return new EventChange(item.id(), "ITEM", type, payload);
    }
    private Map<String,Object> snapshot(CatalogItem item) {
        var value = new LinkedHashMap<String,Object>();
        value.put("code", item.details().code());
        value.put("name", item.details().name());
        value.put("description", item.details().description());
        value.put("itemType", item.details().type());
        value.put("status", item.status());
        return value;
    }
}
