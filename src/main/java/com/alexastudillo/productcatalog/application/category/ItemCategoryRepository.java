package com.alexastudillo.productcatalog.application.category;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.category.ItemCategoryLink;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface ItemCategoryRepository {
    Uni<List<ItemCategoryLink>> links(CompanyId company,UUID item);
    Uni<Void> add(CompanyId company,UUID item,ItemCategoryLink link);
    Uni<Void> remove(CompanyId company,UUID item,UUID category);
}
