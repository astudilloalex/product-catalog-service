package com.alexastudillo.productcatalog.domain;

import java.util.Objects;
import java.util.UUID;

/** Identifies the company that owns catalog data. */
public record CompanyId(UUID value) {
    public CompanyId {
        Objects.requireNonNull(value, "Company ID is required");
    }
}
