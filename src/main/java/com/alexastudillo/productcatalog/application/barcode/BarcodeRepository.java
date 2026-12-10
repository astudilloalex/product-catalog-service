package com.alexastudillo.productcatalog.application.barcode;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.barcode.*;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface BarcodeRepository {
    record Filters(BarcodeType type,Boolean active) {}
    Uni<CatalogBarcode> insert(CatalogBarcode value);
    Uni<CatalogBarcode> update(CatalogBarcode value);
    Uni<Optional<CatalogBarcode>> find(CompanyId company,UUID variant,UUID id);
    Uni<PageResult<CatalogBarcode>> list(CompanyId company,UUID variant,Filters filters,PageRequest page);
    Uni<List<CatalogBarcode>> lookup(CompanyId company,List<BarcodeIdentity> candidates,boolean includeInactive);
}
