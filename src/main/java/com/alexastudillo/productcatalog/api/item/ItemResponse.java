package com.alexastudillo.productcatalog.api.item;

import com.alexastudillo.productcatalog.domain.CatalogStatus;
import com.alexastudillo.productcatalog.domain.item.*;
import java.time.Instant;
import java.util.UUID;
import java.util.List;
import com.alexastudillo.productcatalog.api.media.MediaPreviewResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

public record ItemResponse(UUID id, UUID companyId, String code, String name, String description,
                           ItemType itemType, CatalogStatus status, Instant createdAt, String createdBy,
                           Instant updatedAt, String updatedBy, @JsonInclude(JsonInclude.Include.NON_NULL) List<MediaPreviewResponse> mediaPreview) {
    static ItemResponse from(CatalogItem item) { return from(item,null); }
    static ItemResponse from(CatalogItem item,List<MediaPreviewResponse> preview) {
        return new ItemResponse(item.id(), item.company().value(), item.details().code(), item.details().name(),
                item.details().description(), item.details().type(), item.status(), item.audit().createdAt(),
                item.audit().createdBy(), item.audit().updatedAt(), item.audit().updatedBy(),preview);
    }
}
