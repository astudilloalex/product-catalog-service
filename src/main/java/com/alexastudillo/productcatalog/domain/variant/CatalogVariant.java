package com.alexastudillo.productcatalog.domain.variant;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import java.time.Instant;
import java.util.*;

public record CatalogVariant(UUID id,CompanyId company,UUID itemId,VariantDetails details,String combinationKey,
                             CatalogStatus status,Audit audit) {
    public CatalogVariant {
        Objects.requireNonNull(id);Objects.requireNonNull(company);Objects.requireNonNull(itemId);
        Objects.requireNonNull(details);Objects.requireNonNull(status);Objects.requireNonNull(audit);
        if (combinationKey==null || !combinationKey.matches("[0-9a-f]{64}")) throw DomainViolation.invalid("INVALID_COMBINATION_KEY");
    }
    public static CatalogVariant create(UUID id,CompanyId company,UUID itemId,VariantDetails details,Map<UUID,AttributeValue> axes,String actor,Instant now) {
        return new CatalogVariant(id,company,itemId,details,CombinationKey.compute(details,axes),CatalogStatus.DRAFT,Audit.create(actor,now));
    }
    public CatalogVariant changeStatus(CatalogStatus target,String actor,Instant now) {
        com.alexastudillo.productcatalog.domain.lifecycle.LifecycleRules.requireTransition(status,target);
        if(status==target) return this;
        return new CatalogVariant(id,company,itemId,details,combinationKey,target,audit.update(actor,now));
    }
    public void validateUpdate(VariantDetails desired) {
        if (status==CatalogStatus.ARCHIVED) throw DomainViolation.conflict("VARIANT_ARCHIVED");
        if (status!=CatalogStatus.DRAFT && !details.sku().equals(desired.sku())) throw DomainViolation.conflict("VARIANT_SKU_IMMUTABLE");
        if (status!=CatalogStatus.DRAFT && !details.samePresentation(desired)) throw DomainViolation.conflict("VARIANT_IDENTITY_IMMUTABLE");
    }
    public CatalogVariant update(VariantDetails desired,Map<UUID,AttributeValue> axes,String actor,Instant now) {
        validateUpdate(desired);
        if (details.equals(desired)) return this;
        var hash=details.samePresentation(desired)?combinationKey:CombinationKey.compute(desired,axes);
        return new CatalogVariant(id,company,itemId,desired,hash,status,audit.update(actor,now));
    }
    public CatalogVariant updateAxes(Map<UUID,AttributeValue> axes,String actor,Instant now) {
        var hash=CombinationKey.compute(details,axes);
        if (hash.equals(combinationKey)) return this;
        if (status!=CatalogStatus.DRAFT) throw DomainViolation.conflict("VARIANT_IDENTITY_IMMUTABLE");
        return new CatalogVariant(id,company,itemId,details,hash,status,audit.update(actor,now));
    }
}
