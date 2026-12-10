package com.alexastudillo.productcatalog.domain.category;

import java.time.Instant;
import java.util.UUID;

public record ItemCategoryLink(UUID categoryId, Instant createdAt, String createdBy) {}
