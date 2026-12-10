package com.alexastudillo.productcatalog.infrastructure.variant;

import com.alexastudillo.productcatalog.application.variant.VariantValueKey;
import com.alexastudillo.productcatalog.domain.attribute.SelectionAudit;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity @Table(name="catalog_variant_attribute_selected_options") @IdClass(VariantSelectedOptionEntity.Key.class)
public class VariantSelectedOptionEntity {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="variant_id") public UUID variantId;
    @Id @Column(name="attribute_id") public UUID attributeId;
    @Id @Column(name="option_id") public UUID optionId;
    @Column(name="catalog_item_id",nullable=false,updatable=false) public UUID itemId;
    @Column(name="created_at",nullable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,length=255) public String createdBy;
    public static VariantSelectedOptionEntity from(VariantValueKey key,UUID attribute,SelectionAudit audit) {
        var entity=new VariantSelectedOptionEntity();
        entity.companyId=key.company().value();entity.itemId=key.itemId();entity.variantId=key.variantId();
        entity.attributeId=attribute;entity.optionId=audit.optionId();entity.createdAt=audit.createdAt();entity.createdBy=audit.createdBy();
        return entity;
    }
    public SelectionAudit toDomain() { return new SelectionAudit(optionId,createdAt,createdBy); }
    public static class Key implements java.io.Serializable {
        public UUID companyId;public UUID variantId;public UUID attributeId;public UUID optionId;
        public Key() {}
        public boolean equals(Object value) { return value instanceof Key key && Objects.equals(companyId,key.companyId)
                && Objects.equals(variantId,key.variantId) && Objects.equals(attributeId,key.attributeId) && Objects.equals(optionId,key.optionId); }
        public int hashCode() { return Objects.hash(companyId,variantId,attributeId,optionId); }
    }
}
