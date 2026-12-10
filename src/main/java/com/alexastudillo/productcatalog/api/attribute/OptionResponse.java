package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.domain.attribute.AttributeOption;
import java.time.Instant;
import java.util.UUID;

public record OptionResponse(UUID id,UUID companyId,UUID attributeId,String code,String label,String description,int sortOrder,
                             boolean isActive,Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static OptionResponse from(AttributeOption value) {
        var details=value.details();var audit=value.audit();
        return new OptionResponse(value.id(),value.company().value(),value.attributeId(),details.code(),details.label(),
                details.description(),details.sortOrder(),value.active(),audit.createdAt(),audit.createdBy(),audit.updatedAt(),audit.updatedBy());
    }
}
