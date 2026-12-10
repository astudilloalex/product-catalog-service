package com.alexastudillo.productcatalog.domain.lifecycle;

import com.alexastudillo.productcatalog.domain.*;

public final class LifecycleRules {
    private LifecycleRules() {}
    public static void requireTransition(CatalogStatus current,CatalogStatus target) {
        if(current==target) return;
        var allowed=switch(current) {
            case DRAFT -> target==CatalogStatus.ACTIVE || target==CatalogStatus.ARCHIVED;
            case ACTIVE -> target==CatalogStatus.INACTIVE || target==CatalogStatus.ARCHIVED;
            case INACTIVE -> target==CatalogStatus.ACTIVE || target==CatalogStatus.ARCHIVED;
            case ARCHIVED -> false;
        };
        if(!allowed) throw DomainViolation.conflict("INVALID_LIFECYCLE_TRANSITION");
    }
    public static void preventLastActiveVariant(CatalogStatus parent,CatalogStatus current,CatalogStatus target,long activeCount) {
        if(parent==CatalogStatus.ACTIVE && current==CatalogStatus.ACTIVE && target!=CatalogStatus.ACTIVE && activeCount<=1) {
            throw DomainViolation.conflict("LAST_ACTIVE_VARIANT");
        }
    }
    public static boolean effectiveAvailability(CatalogStatus item,CatalogStatus variant) {
        return item==CatalogStatus.ACTIVE && variant==CatalogStatus.ACTIVE;
    }
}
