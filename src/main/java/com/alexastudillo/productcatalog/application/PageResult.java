package com.alexastudillo.productcatalog.application;
import java.util.List;

public record PageResult<T>(List<T> items, int page, int limit, long total) {
    public PageResult { items = List.copyOf(items); }
}
