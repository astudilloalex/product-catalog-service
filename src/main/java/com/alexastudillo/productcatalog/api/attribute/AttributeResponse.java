package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.domain.attribute.*;
import java.time.Instant;
import java.util.UUID;

public record AttributeResponse(UUID id,UUID companyId,String code,String name,String description,AttributeDataType dataType,
                                String unitOfMeasureCode,boolean isActive,Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static AttributeResponse from(AttributeDefinition value) {
        var details=value.details();var audit=value.audit();
        return new AttributeResponse(value.id(),value.company().value(),details.code(),details.name(),details.description(),
                details.dataType(),details.unitOfMeasureCode(),value.active(),audit.createdAt(),audit.createdBy(),audit.updatedAt(),audit.updatedBy());
    }
}
