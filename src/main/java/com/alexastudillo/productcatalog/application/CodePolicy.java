package com.alexastudillo.productcatalog.application;

public final class CodePolicy {
    private CodePolicy() {}
    /** Trim surrounding whitespace; codes remain case-sensitive. */
    public static String normalize(String code, int maxLength) {
        if (code == null || code.strip().isEmpty() || code.strip().length() > maxLength) {
            throw CatalogException.invalid("INVALID_CODE");
        }
        return code.strip();
    }
}
