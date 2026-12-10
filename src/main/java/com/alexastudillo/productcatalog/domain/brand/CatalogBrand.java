package com.alexastudillo.productcatalog.domain.brand;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record CatalogBrand(UUID id, CompanyId company, BrandDetails details, boolean active, Audit audit) {
    public CatalogBrand {
        Objects.requireNonNull(id);
        Objects.requireNonNull(company);
        Objects.requireNonNull(details);
        Objects.requireNonNull(audit);
    }
    public static CatalogBrand create(UUID id, CompanyId company, BrandDetails details, String actor, Instant now) {
        return new CatalogBrand(id,company,details,true,Audit.create(actor,now));
    }
    public CatalogBrand update(BrandDetails changed, String actor, Instant now) {
        if (details.equals(changed)) return this;
        return new CatalogBrand(id,company,changed,active,audit.update(actor,now));
    }
    public CatalogBrand changeActive(boolean value,String actor,Instant now) {
        if (active == value) return this;
        return new CatalogBrand(id,company,details,value,audit.update(actor,now));
    }
}
