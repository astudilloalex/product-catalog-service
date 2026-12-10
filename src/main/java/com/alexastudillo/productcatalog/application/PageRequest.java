package com.alexastudillo.productcatalog.application;

public record PageRequest(int page, int limit) {
    public PageRequest {
        if (page < 0 || limit < 1 || limit > 100 || (long) page * limit > Integer.MAX_VALUE) {
            throw CatalogException.invalid("INVALID_PAGINATION");
        }
    }
    public int offset() { return page * limit; }
}
