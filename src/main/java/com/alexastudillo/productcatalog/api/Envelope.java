package com.alexastudillo.productcatalog.api;

public record Envelope<T>(int status, String code, T data) {
    public static <T> Envelope<T> success(int status, String code, T data) {
        return new Envelope<>(status, code, data);
    }
    public record Error(int status, String code) {}
}
