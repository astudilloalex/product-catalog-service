package com.alexastudillo.productcatalog.api.configuration;

import com.alexastudillo.productcatalog.domain.attribute.*;
import java.time.Instant;
import java.util.UUID;

public record ConfigurationResponse(UUID companyId,UUID itemId,UUID attributeId,AttributeScope scope,
                                    boolean isRequired,boolean isVariantAxis,int sortOrder,
                                    Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
    static ConfigurationResponse from(ItemAttributeConfiguration value) {
        var d=value.details();var a=value.audit();
        return new ConfigurationResponse(value.company().value(),value.itemId(),value.attributeId(),d.scope(),d.required(),
                d.variantAxis(),d.sortOrder(),a.createdAt(),a.createdBy(),a.updatedAt(),a.updatedBy());
    }
}
