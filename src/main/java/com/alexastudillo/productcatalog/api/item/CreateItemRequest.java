package com.alexastudillo.productcatalog.api.item;

import com.alexastudillo.productcatalog.domain.item.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateItemRequest(@NotBlank String code, @NotBlank String name, String description, @NotNull ItemType itemType) {
    ItemDetails toDomain() { return new ItemDetails(code, name, description, itemType); }
}
