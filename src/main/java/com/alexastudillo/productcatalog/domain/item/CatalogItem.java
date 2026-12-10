package com.alexastudillo.productcatalog.domain.item;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record CatalogItem(UUID id, CompanyId company, ItemDetails details, CatalogStatus status, Audit audit) {
    public CatalogItem {
        Objects.requireNonNull(id);
        Objects.requireNonNull(company);
        Objects.requireNonNull(details);
        Objects.requireNonNull(status);
        Objects.requireNonNull(audit);
    }
    public static CatalogItem create(UUID id, CompanyId company, ItemDetails details, String actor, Instant now) {
        return new CatalogItem(id, company, details, CatalogStatus.DRAFT, Audit.create(actor, now));
    }
    public CatalogItem changeStatus(CatalogStatus target,String actor,Instant now) {
        com.alexastudillo.productcatalog.domain.lifecycle.LifecycleRules.requireTransition(status,target);
        if(status==target) return this;
        return new CatalogItem(id,company,details,target,audit.update(actor,now));
    }
    public CatalogItem update(ItemDetails replacement, String actor, Instant now) {
        if (details.equals(replacement)) return this;
        if (status == CatalogStatus.ARCHIVED) throw DomainViolation.conflict("ITEM_ARCHIVED");
        if (replacement.type() != details.type()) throw DomainViolation.conflict("ITEM_TYPE_IMMUTABLE");
        if (status != CatalogStatus.DRAFT && !replacement.code().equals(details.code())) {
            throw DomainViolation.conflict("ITEM_CODE_IMMUTABLE");
        }
        return new CatalogItem(id, company, replacement, status, audit.update(actor, now));
    }
}
