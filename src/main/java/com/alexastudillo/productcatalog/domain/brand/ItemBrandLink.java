package com.alexastudillo.productcatalog.domain.brand;

import java.time.Instant;
import java.util.UUID;

public record ItemBrandLink(UUID brandId, Instant createdAt, String createdBy) {}
