package com.alexastudillo.productcatalog.application.item;

import com.alexastudillo.productcatalog.domain.CatalogStatus;
import com.alexastudillo.productcatalog.domain.item.ItemType;

public record ItemFilters(String code, String name, ItemType itemType, CatalogStatus status, java.util.UUID brandId) {}
