package com.alexastudillo.productcatalog.infrastructure.variant;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.variant.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import io.quarkus.panache.common.Sort;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class PanacheVariantValueRepository implements VariantValueRepository {
    private static final String VARIANT="companyId = ?1 and itemId = ?2 and variantId = ?3";
    private static final String ATTRIBUTE=VARIANT+" and attributeId = ?4";
    @Inject VariantScalarValuePanache scalar;
    public Uni<List<StoredAttributeValue>> values(VariantValueKey key) {
        return scalar.find(VARIANT,Sort.by("attributeId"),key.company().value(),key.itemId(),key.variantId()).list()
                .map(rows -> rows.stream().map(VariantScalarValueEntity::toDomain).toList());
    }
    public Uni<Optional<StoredAttributeValue>> value(VariantValueKey key,UUID attributeId) {
        return scalar.find(ATTRIBUTE,key.company().value(),key.itemId(),key.variantId(),attributeId).firstResult()
                .map(row -> Optional.ofNullable(row).map(VariantScalarValueEntity::toDomain));
    }
    public Uni<Void> apply(VariantValueKey key,StoredAttributeValue before,StoredAttributeValue after) {
        if (before==null && after==null) return Uni.createFrom().voidItem();
        if (after!=null && after.value() instanceof AttributeValue.MultiSelect) throw CatalogException.invalid("INVALID_AXIS_VALUE");
        if (after==null) return scalar.delete(ATTRIBUTE,key.company().value(),key.itemId(),key.variantId(),before.attributeId()).replaceWithVoid();
        if (before==null) return scalar.persistAndFlush(VariantScalarValueEntity.from(key,after)).replaceWithVoid();
        return scalar.find(ATTRIBUTE,key.company().value(),key.itemId(),key.variantId(),after.attributeId()).firstResult().chain(row -> {
            if (row==null) throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
            row.apply(after);return scalar.flush();
        });
    }
}
