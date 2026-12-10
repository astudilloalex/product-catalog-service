package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import io.smallrye.mutiny.Uni;
import java.util.List;

public interface SearchRepository {
    Uni<PageResult<CatalogItemSummary>> search(List<CompanyId> companies,SearchCriteria criteria,PageRequest page);
    Uni<GroupPage> group(List<CompanyId> companies,SearchCriteria criteria,GroupKind group,PageRequest page);
}
