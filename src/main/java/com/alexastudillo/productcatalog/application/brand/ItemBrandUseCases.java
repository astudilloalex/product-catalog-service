package com.alexastudillo.productcatalog.application.brand;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.brand.ItemBrandLink;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;
import java.util.function.UnaryOperator;

@ApplicationScoped
public class ItemBrandUseCases {
    private static final int MAX_LINKS=1000;
    @Inject BrandRepository brands;
    @Inject CatalogItemRepository items;
    @Inject ItemBrandRepository links;
    @Inject TransactionPort transactions;
    @Inject CompanyAccessPort access;
    @Inject RequestContext context;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    public Uni<List<ItemBrandLink>> list(CompanyId company,UUID item) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,item).chain(value -> {
            if (value.isEmpty()) throw CatalogException.notFound();
            return links.links(company,item);
        }));
    }
    public Uni<List<ItemBrandLink>> add(CompanyId company,UUID item,UUID brand) {
        return mutate(company,item,current -> { current.add(brand); return current; });
    }
    public Uni<List<ItemBrandLink>> remove(CompanyId company,UUID item,UUID brand) {
        return mutate(company,item,current -> { current.remove(brand); return current; });
    }
    public Uni<List<ItemBrandLink>> replace(CompanyId company,UUID item,List<UUID> requested) {
        if (requested==null || requested.size()>MAX_LINKS || requested.stream().anyMatch(Objects::isNull)) {
            throw CatalogException.invalid("INVALID_BRAND_SET");
        }
        var desired=new TreeSet<>(requested);
        if (desired.size()!=requested.size()) throw CatalogException.invalid("DUPLICATE_BRAND_ID");
        return mutate(company,item,current -> desired);
    }
    private Uni<List<ItemBrandLink>> mutate(CompanyId company,UUID item,UnaryOperator<Set<UUID>> operation) {
        access.requireCompany(company);
        return transactions.write(() -> brands.lockCatalog(company).chain(() -> items.lock(company,item))
                .chain(value -> {
                    var existing=value.orElseThrow(CatalogException::notFound);
                    if (existing.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
                    return links.links(company,item);
                }).chain(current -> apply(company,item,current,operation)));
    }
    private Uni<List<ItemBrandLink>> apply(CompanyId company,UUID item,List<ItemBrandLink> current,UnaryOperator<Set<UUID>> operation) {
        var before=new TreeSet<UUID>(); current.forEach(link -> before.add(link.brandId()));
        var after=new TreeSet<>(operation.apply(new TreeSet<>(before)));
        if (after.size()>MAX_LINKS) throw CatalogException.conflict("BRAND_SET_LIMIT");
        if (before.equals(after)) return Uni.createFrom().item(current);
        var additions=new TreeSet<>(after); additions.removeAll(before);
        var removals=new TreeSet<>(before); removals.removeAll(after);
        return validate(company,additions)
                .chain(() -> writeChanges(company,item,additions,removals))
                .chain(() -> outbox.emit(new EventChange(item,"ITEM",EventType.ITEM_BRANDS_CHANGED,
                        Map.of("before",List.copyOf(before),"after",List.copyOf(after),"added",List.copyOf(additions),"removed",List.copyOf(removals)))))
                .chain(() -> links.links(company,item));
    }
    private Uni<Void> validate(CompanyId company,Set<UUID> additions) {
        return Multi.createFrom().iterable(additions).onItem().transformToUniAndConcatenate(id ->
                brands.find(company,id).invoke(value -> {
                    var brand=value.orElseThrow(CatalogException::notFound);
                    if (!brand.active()) throw CatalogException.conflict("INACTIVE_BRAND");
                })).collect().asList().replaceWithVoid();
    }
    private Uni<Void> writeChanges(CompanyId company,UUID item,Set<UUID> additions,Set<UUID> removals) {
        var now=clock.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        var actor=context.actor();
        return Multi.createFrom().iterable(removals).onItem().transformToUniAndConcatenate(id -> links.remove(company,item,id).replaceWith(id))
                .collect().asList().chain(() -> Multi.createFrom().iterable(additions).onItem().transformToUniAndConcatenate(id ->
                        links.add(company,item,new ItemBrandLink(id,now,actor)).replaceWith(id)).collect().asList()).replaceWithVoid();
    }
}
