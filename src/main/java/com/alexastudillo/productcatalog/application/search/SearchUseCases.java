package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class SearchUseCases {
    @Inject SearchRepository repository;
    @Inject CompanyAccessPort access;
    @Inject TransactionPort transactions;
    public Uni<PageResult<CatalogItemSummary>> search(List<CompanyId> companies,SearchCriteria criteria,PageRequest page) {
        validate(companies,page);
        if(companies.isEmpty()) return Uni.createFrom().item(new PageResult<>(List.of(),page.page(),page.limit(),0));
        return transactions.read(() -> repository.search(companies,criteria,page));
    }
    public Uni<GroupPage> group(List<CompanyId> companies,SearchCriteria criteria,GroupKind group,PageRequest page) {
        validate(companies,page);
        if(group==null) throw CatalogException.invalid("INVALID_GROUP_KIND");
        if(companies.isEmpty()) return Uni.createFrom().item(new GroupPage(List.of(),page.page(),page.limit(),0,0));
        return transactions.read(() -> repository.group(companies,criteria,group,page));
    }
    private void validate(List<CompanyId> companies,PageRequest page) {
        if(companies==null || companies.size()>100 || companies.stream().anyMatch(Objects::isNull)
                || new HashSet<>(companies).size()!=companies.size()) throw CatalogException.invalid("INVALID_COMPANY_SCOPE");
        if(page.offset()>10000) throw CatalogException.invalid("SEARCH_PAGE_LIMIT");
        if(!companies.isEmpty()) access.requireCompanies(companies);
    }
}
