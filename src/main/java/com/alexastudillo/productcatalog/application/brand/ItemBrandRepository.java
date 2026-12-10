package com.alexastudillo.productcatalog.application.brand;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.brand.ItemBrandLink;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface ItemBrandRepository {
    Uni<List<ItemBrandLink>> links(CompanyId company,UUID item);
    Uni<com.alexastudillo.productcatalog.application.PageResult<UUID>> findItemIdsByBrands(CompanyId company,Set<UUID> brandIds,com.alexastudillo.productcatalog.application.PageRequest page);
    Uni<Void> add(CompanyId company,UUID item,ItemBrandLink link);
    Uni<Void> remove(CompanyId company,UUID item,UUID brand);
}
