package com.alexastudillo.productcatalog.application.media;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.media.CatalogMedia;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface MediaRepository {
    Uni<CatalogMedia> insert(CatalogMedia value);
    Uni<CatalogMedia> update(CatalogMedia value);
    Uni<Optional<CatalogMedia>> find(CompanyId company,UUID itemId,UUID mediaId);
    Uni<PageResult<CatalogMedia>> list(CompanyId company,UUID itemId,UUID variantId,PageRequest page);
    Uni<List<CatalogMedia>> forReorder(CompanyId company,UUID itemId);
    Uni<List<CatalogMedia>> preview(CompanyId company,UUID itemId,UUID variantId);
    Uni<Void> remove(CompanyId company,UUID itemId,UUID mediaId);
}
