package com.alexastudillo.productcatalog.application.category;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.item.CatalogItemRepository;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.category.ItemCategoryLink;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;
import java.util.function.UnaryOperator;

@ApplicationScoped
public class ItemCategoryUseCases {
    private static final int MAX_LINKS=1000;
    @Inject CategoryRepository categories;
    @Inject CatalogItemRepository items;
    @Inject ItemCategoryRepository links;
    @Inject TransactionPort transactions;
    @Inject CompanyAccessPort access;
    @Inject RequestContext context;
    @Inject Clock clock;
    @Inject OutboxPort outbox;

    public Uni<List<ItemCategoryLink>> list(CompanyId company,UUID item) {
        access.requireCompany(company);
        return transactions.read(() -> items.find(company,item).chain(value -> {
            if (value.isEmpty()) throw CatalogException.notFound();
            return links.links(company,item);
        }));
    }
    public Uni<List<ItemCategoryLink>> add(CompanyId company,UUID item,UUID category) {
        return mutate(company,item,current -> { current.add(category); return current; });
    }
    public Uni<List<ItemCategoryLink>> remove(CompanyId company,UUID item,UUID category) {
        return mutate(company,item,current -> { current.remove(category); return current; });
    }
    public Uni<List<ItemCategoryLink>> replace(CompanyId company,UUID item,List<UUID> requested) {
        if (requested==null || requested.size()>MAX_LINKS || requested.stream().anyMatch(Objects::isNull)) {
            throw CatalogException.invalid("INVALID_CATEGORY_SET");
        }
        var desired=new TreeSet<>(requested);
        if (desired.size()!=requested.size()) throw CatalogException.invalid("DUPLICATE_CATEGORY_ID");
        return mutate(company,item,current -> desired);
    }
    private Uni<List<ItemCategoryLink>> mutate(CompanyId company,UUID item,UnaryOperator<Set<UUID>> operation) {
        access.requireCompany(company);
        return transactions.write(() -> categories.lockHierarchy(company).chain(() -> items.lock(company,item))
                .chain(value -> {
                    var existing=value.orElseThrow(CatalogException::notFound);
                    if (existing.status()==CatalogStatus.ARCHIVED) throw CatalogException.conflict("ITEM_ARCHIVED");
                    return links.links(company,item);
                }).chain(current -> apply(company,item,current,operation)));
    }
    private Uni<List<ItemCategoryLink>> apply(CompanyId company,UUID item,List<ItemCategoryLink> current,UnaryOperator<Set<UUID>> operation) {
        var before=new TreeSet<UUID>(); current.forEach(link -> before.add(link.categoryId()));
        var after=new TreeSet<>(operation.apply(new TreeSet<>(before)));
        if (after.size()>MAX_LINKS) throw CatalogException.conflict("CATEGORY_SET_LIMIT");
        if (before.equals(after)) return Uni.createFrom().item(current);
        var additions=new TreeSet<>(after); additions.removeAll(before);
        var removals=new TreeSet<>(before); removals.removeAll(after);
        return validate(company,additions)
                .chain(() -> writeChanges(company,item,additions,removals))
                .chain(() -> outbox.emit(new EventChange(item,"ITEM",EventType.ITEM_CATEGORIES_CHANGED,
                        Map.of("before",List.copyOf(before),"after",List.copyOf(after),"added",List.copyOf(additions),"removed",List.copyOf(removals)))))
                .chain(() -> links.links(company,item));
    }
    private Uni<Void> validate(CompanyId company,Set<UUID> additions) {
        return Multi.createFrom().iterable(additions).onItem().transformToUniAndConcatenate(id ->
                categories.find(company,id).invoke(value -> {
                    var category=value.orElseThrow(CatalogException::notFound);
                    if (!category.active()) throw CatalogException.conflict("INACTIVE_CATEGORY");
                })).collect().asList().replaceWithVoid();
    }
    private Uni<Void> writeChanges(CompanyId company,UUID item,Set<UUID> additions,Set<UUID> removals) {
        var now=clock.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        var actor=context.actor();
        return Multi.createFrom().iterable(removals).onItem().transformToUniAndConcatenate(id -> links.remove(company,item,id).replaceWith(id))
                .collect().asList().chain(() -> Multi.createFrom().iterable(additions).onItem().transformToUniAndConcatenate(id ->
                        links.add(company,item,new ItemCategoryLink(id,now,actor)).replaceWith(id)).collect().asList()).replaceWithVoid();
    }
}
