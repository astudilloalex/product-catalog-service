package com.alexastudillo.productcatalog.domain;

public final class CatalogText {
    private CatalogText() {}
    public static String required(String value, int limit, String errorCode) {
        if (value == null || value.strip().isEmpty() || value.strip().length() > limit) {
            throw DomainViolation.invalid(errorCode);
        }
        return value.strip();
    }
}
