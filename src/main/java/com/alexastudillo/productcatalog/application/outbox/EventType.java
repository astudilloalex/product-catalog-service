package com.alexastudillo.productcatalog.application.outbox;

public enum EventType {
    ITEM_CREATED("item.created"), ITEM_UPDATED("item.updated"), ITEM_STATUS_CHANGED("item.status-changed"),
    VARIANT_CREATED("variant.created"), VARIANT_UPDATED("variant.updated"), VARIANT_STATUS_CHANGED("variant.status-changed"),
    CATEGORY_CREATED("category.created"), CATEGORY_UPDATED("category.updated"), CATEGORY_STATUS_CHANGED("category.status-changed"),
    BRAND_CREATED("brand.created"), BRAND_UPDATED("brand.updated"), BRAND_STATUS_CHANGED("brand.status-changed"),
    ATTRIBUTE_CREATED("attribute.created"), ATTRIBUTE_UPDATED("attribute.updated"), ATTRIBUTE_STATUS_CHANGED("attribute.status-changed"),
    ATTRIBUTE_OPTION_CREATED("attribute-option.created"), ATTRIBUTE_OPTION_UPDATED("attribute-option.updated"),
    ATTRIBUTE_OPTION_STATUS_CHANGED("attribute-option.status-changed"),
    ITEM_CATEGORIES_CHANGED("item.categories-changed"), ITEM_BRANDS_CHANGED("item.brands-changed"),
    ITEM_ATTRIBUTE_CONFIGURATION_CHANGED("item.attribute-configuration-changed"),
    ITEM_ATTRIBUTE_VALUES_CHANGED("item.attribute-values-changed"), ITEM_MEDIA_REORDERED("item.media-reordered"),
    VARIANT_ATTRIBUTE_VALUES_CHANGED("variant.attribute-values-changed"),
    BARCODE_CREATED("barcode.created"), BARCODE_UPDATED("barcode.updated"), BARCODE_STATUS_CHANGED("barcode.status-changed"),
    MEDIA_CREATED("media.created"), MEDIA_UPDATED("media.updated"), MEDIA_REMOVED("media.removed");
    private final String name;
    EventType(String name) { this.name = name; }
    public String wireName() { return "catalog." + name + ".v1"; }
    public int version() { return 1; }
}
