package com.alexastudillo.productcatalog.domain.category;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record CatalogCategory(UUID id, CompanyId company, CategoryDetails details, boolean active, Audit audit) {
    public CatalogCategory {
        Objects.requireNonNull(id);
        Objects.requireNonNull(company);
        Objects.requireNonNull(details);
        Objects.requireNonNull(audit);
        if (id.equals(details.parentId())) throw DomainViolation.conflict("CATEGORY_CYCLE");
    }
    public static CatalogCategory create(UUID id, CompanyId company, CategoryDetails details, String actor, Instant now) {
        return new CatalogCategory(id,company,details,true,Audit.create(actor,now));
    }
    public CatalogCategory update(CategoryDetails changed, String actor, Instant now) {
        if (details.equals(changed)) return this;
        return new CatalogCategory(id,company,changed,active,audit.update(actor,now));
    }
    public CatalogCategory changeActive(boolean value,String actor,Instant now) {
        if (active == value) return this;
        return new CatalogCategory(id,company,details,value,audit.update(actor,now));
    }
}
