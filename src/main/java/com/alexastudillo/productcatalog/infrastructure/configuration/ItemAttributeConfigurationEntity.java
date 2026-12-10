package com.alexastudillo.productcatalog.infrastructure.configuration;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.*;

@Entity @Table(name="catalog_item_attributes") @IdClass(ItemAttributeConfigurationEntity.Key.class)
public class ItemAttributeConfigurationEntity {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="catalog_item_id") public UUID itemId;
    @Id @Column(name="attribute_id") public UUID attributeId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name="scope",columnDefinition="attribute_scope",nullable=false) public AttributeScope scope;
    @Column(name="is_required",nullable=false) public boolean required;
    @Column(name="is_variant_axis",nullable=false) public boolean variantAxis;
    @Column(name="sort_order",nullable=false) public int sortOrder;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static ItemAttributeConfigurationEntity from(ItemAttributeConfiguration value) {
        var entity=new ItemAttributeConfigurationEntity();
        entity.companyId=value.company().value();entity.itemId=value.itemId();entity.attributeId=value.attributeId();
        entity.createdAt=value.audit().createdAt();entity.createdBy=value.audit().createdBy();
        entity.apply(value);return entity;
    }
    public void apply(ItemAttributeConfiguration value) {
        var d=value.details();scope=d.scope();required=d.required();variantAxis=d.variantAxis();sortOrder=d.sortOrder();
        updatedAt=value.audit().updatedAt();updatedBy=value.audit().updatedBy();
    }
    public ItemAttributeConfiguration toDomain() {
        return new ItemAttributeConfiguration(new CompanyId(companyId),itemId,attributeId,
                new ConfigurationDetails(scope,required,variantAxis,sortOrder),new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
    public static class Key implements java.io.Serializable {
        public UUID companyId;public UUID itemId;public UUID attributeId;
        public Key() {}
        @Override public boolean equals(Object value) {
            return value instanceof Key key && Objects.equals(companyId,key.companyId) && Objects.equals(itemId,key.itemId)
                    && Objects.equals(attributeId,key.attributeId);
        }
        @Override public int hashCode() { return Objects.hash(companyId,itemId,attributeId); }
    }
}
