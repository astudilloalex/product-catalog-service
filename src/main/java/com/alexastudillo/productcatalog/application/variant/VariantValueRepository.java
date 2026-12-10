package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.domain.attribute.StoredAttributeValue;
import io.smallrye.mutiny.Uni;
import java.util.*;

public interface VariantValueRepository {
    Uni<List<StoredAttributeValue>> values(VariantValueKey key);
    Uni<Optional<StoredAttributeValue>> value(VariantValueKey key,UUID attributeId);
    Uni<Void> apply(VariantValueKey key,StoredAttributeValue before,StoredAttributeValue after);
}
