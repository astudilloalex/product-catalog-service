package com.alexastudillo.productcatalog.domain;

public final class DomainViolation extends RuntimeException {
    public enum Kind { INVALID, CONFLICT }
    private final Kind kind;
    public DomainViolation(Kind kind, String code) { super(code); this.kind = kind; }
    public Kind kind() { return kind; }
    public String code() { return getMessage(); }
    public static DomainViolation invalid(String code) { return new DomainViolation(Kind.INVALID, code); }
    public static DomainViolation conflict(String code) { return new DomainViolation(Kind.CONFLICT, code); }
}
