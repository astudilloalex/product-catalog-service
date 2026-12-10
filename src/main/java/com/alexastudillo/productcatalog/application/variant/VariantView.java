package com.alexastudillo.productcatalog.application.variant;
import com.alexastudillo.productcatalog.domain.variant.CatalogVariant;
import java.util.*;

public record VariantView(CatalogVariant variant,List<UUID> brandIds) {
    public VariantView { brandIds=List.copyOf(brandIds); }
}
