package com.alexastudillo.productcatalog.api.configuration;

import com.alexastudillo.productcatalog.domain.attribute.*;
import jakarta.validation.constraints.NotNull;

public record PutConfigurationRequest(@NotNull AttributeScope scope,Boolean isRequired,Boolean isVariantAxis,Integer sortOrder) {
    ConfigurationDetails toDomain() {
        return new ConfigurationDetails(scope,Boolean.TRUE.equals(isRequired),Boolean.TRUE.equals(isVariantAxis),sortOrder==null?0:sortOrder);
    }
}
