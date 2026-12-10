package com.alexastudillo.productcatalog.domain.attribute;

/** Facts loaded under the item lock before configuration changes. */
public record ConfigurationFacts(boolean hasValues,boolean hasVariants,boolean hasActiveVariants,
                                 boolean hasItemValue,boolean activeVariantsMissingValue) {}
