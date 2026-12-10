package com.alexastudillo.productcatalog.infrastructure.variant;

import com.alexastudillo.productcatalog.application.variant.VariantValueKey;
import com.alexastudillo.productcatalog.domain.attribute.StoredAttributeValue;
import com.alexastudillo.productcatalog.infrastructure.value.ScalarValueColumns;
import jakarta.persistence.*;
import java.util.*;

@Entity @Table(name="catalog_variant_attribute_values") @IdClass(VariantScalarValueEntity.Key.class)
public class VariantScalarValueEntity extends ScalarValueColumns {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="variant_id") public UUID variantId;
    @Id @Column(name="attribute_id") public UUID attributeId;
    @Column(name="catalog_item_id",nullable=false,updatable=false) public UUID itemId;
    public static VariantScalarValueEntity from(VariantValueKey key,StoredAttributeValue value) {
        var entity=new VariantScalarValueEntity();
        entity.companyId=key.company().value();entity.itemId=key.itemId();entity.variantId=key.variantId();
        entity.attributeId=value.attributeId();entity.initialize(value);return entity;
    }
    public StoredAttributeValue toDomain() { return toDomain(attributeId); }
    public static class Key implements java.io.Serializable {
        public UUID companyId;public UUID variantId;public UUID attributeId;
        public Key() {}
        public boolean equals(Object value) { return value instanceof Key key && Objects.equals(companyId,key.companyId)
                && Objects.equals(variantId,key.variantId) && Objects.equals(attributeId,key.attributeId); }
        public int hashCode() { return Objects.hash(companyId,variantId,attributeId); }
    }
}
