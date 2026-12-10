package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;

public final class ConfigurationRules {
    private ConfigurationRules() {}
    public static void validate(ConfigurationDetails original,ConfigurationDetails desired,AttributeDataType type,
                                CatalogStatus itemStatus,ConfigurationFacts facts) {
        if (desired.variantAxis() && type==AttributeDataType.MULTI_SELECT) throw DomainViolation.invalid("MULTI_SELECT_AXIS");
        if (original!=null && facts.hasValues() &&
                (original.scope()!=desired.scope() || original.variantAxis()!=desired.variantAxis())) {
            throw DomainViolation.conflict("CONFIGURATION_HAS_VALUES");
        }
        var wasAxis=original!=null && original.variantAxis();
        if (wasAxis!=desired.variantAxis() && facts.hasVariants()) throw DomainViolation.conflict("VARIANT_IDENTITY_EXISTS");
        validateRequired(desired,itemStatus,facts);
    }
    private static void validateRequired(ConfigurationDetails desired,CatalogStatus status,ConfigurationFacts facts) {
        if (!desired.required()) return;
        if (desired.scope()==AttributeScope.ITEM && status==CatalogStatus.ACTIVE && !facts.hasItemValue()) {
            throw DomainViolation.conflict("ACTIVE_ITEM_REQUIRES_VALUE");
        }
        if (desired.scope()==AttributeScope.VARIANT && facts.activeVariantsMissingValue()) {
            throw DomainViolation.conflict("ACTIVE_VARIANT_REQUIRES_VALUE");
        }
    }
    public static void validateRemoval(ConfigurationDetails original,CatalogStatus itemStatus,ConfigurationFacts facts) {
        if (facts.hasValues()) throw DomainViolation.conflict("CONFIGURATION_HAS_VALUES");
        if (original.variantAxis() && facts.hasVariants()) throw DomainViolation.conflict("VARIANT_IDENTITY_EXISTS");
        if (original.required() && ((original.scope()==AttributeScope.ITEM && itemStatus==CatalogStatus.ACTIVE)
                || (original.scope()==AttributeScope.VARIANT && facts.hasActiveVariants()))) {
            throw DomainViolation.conflict("ACTIVE_REQUIRED_CONFIGURATION");
        }
    }
}
