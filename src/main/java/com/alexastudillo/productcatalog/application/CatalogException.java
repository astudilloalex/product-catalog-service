package com.alexastudillo.productcatalog.application;

/** A safe, stable failure code that can cross the application boundary. */
public final class CatalogException extends RuntimeException {
    public enum Kind { INVALID, NOT_FOUND, CONFLICT, UNPROCESSABLE, BAD_DEPENDENCY, UNAVAILABLE }
    private final Kind kind;
    private final String code;

    public CatalogException(Kind kind, String code) {
        super(code);
        this.kind = kind;
        this.code = code;
    }

    public Kind kind() { return kind; }
    public String code() { return code; }
    public static CatalogException invalid(String code) { return new CatalogException(Kind.INVALID, code); }
    public static CatalogException notFound() { return new CatalogException(Kind.NOT_FOUND, "NOT_FOUND"); }
    public static CatalogException conflict(String code) { return new CatalogException(Kind.CONFLICT, code); }
}
