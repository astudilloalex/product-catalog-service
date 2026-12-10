package com.alexastudillo.productcatalog.domain.attribute;
import java.time.Instant;
import java.util.UUID;

public record SelectionAudit(UUID optionId,Instant createdAt,String createdBy) {}
