package com.alexastudillo.productcatalog.domain.barcode;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record CatalogBarcode(UUID id,CompanyId company,UUID variantId,BarcodeIdentity identity,boolean active,Audit audit) {
    public CatalogBarcode {
        Objects.requireNonNull(id);Objects.requireNonNull(company);Objects.requireNonNull(variantId);
        Objects.requireNonNull(identity);Objects.requireNonNull(audit);
    }
    public static CatalogBarcode create(UUID id,CompanyId company,UUID variantId,BarcodeIdentity identity,String actor,Instant now) {
        return new CatalogBarcode(id,company,variantId,identity,true,Audit.create(actor,now));
    }
    public CatalogBarcode changeActive(boolean desired,String actor,Instant now) {
        if(active==desired) return this;
        return new CatalogBarcode(id,company,variantId,identity,desired,audit.update(actor,now));
    }
}
