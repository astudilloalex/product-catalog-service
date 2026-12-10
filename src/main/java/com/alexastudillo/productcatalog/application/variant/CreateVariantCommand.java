package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import com.alexastudillo.productcatalog.domain.variant.VariantDetails;
import java.util.*;

public record CreateVariantCommand(VariantDetails details,Map<UUID,AttributeValue> axes) {
    public CreateVariantCommand { axes=Map.copyOf(axes); }
}
