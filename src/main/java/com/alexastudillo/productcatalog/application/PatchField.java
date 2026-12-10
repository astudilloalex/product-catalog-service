package com.alexastudillo.productcatalog.application;

/** Distinguishes an omitted property from an explicitly supplied null. */
public record PatchField<T>(boolean supplied, T value) {
    public static <T> PatchField<T> omitted() { return new PatchField<>(false, null); }
    public static <T> PatchField<T> of(T value) { return new PatchField<>(true, value); }
    public T orElse(T existing) { return supplied ? value : existing; }
}
