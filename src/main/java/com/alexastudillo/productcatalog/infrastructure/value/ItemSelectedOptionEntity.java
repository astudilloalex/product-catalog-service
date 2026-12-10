package com.alexastudillo.productcatalog.infrastructure.value;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.SelectionAudit;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity @Table(name="catalog_item_attribute_selected_options") @IdClass(ItemSelectedOptionEntity.Key.class)
public class ItemSelectedOptionEntity {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="catalog_item_id") public UUID itemId;
    @Id @Column(name="attribute_id") public UUID attributeId;
    @Id @Column(name="option_id") public UUID optionId;
    @Column(name="created_at",nullable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,length=255) public String createdBy;
    public static ItemSelectedOptionEntity from(CompanyId company,UUID item,UUID attribute,SelectionAudit audit) {
        var entity=new ItemSelectedOptionEntity();
        entity.companyId=company.value();entity.itemId=item;entity.attributeId=attribute;entity.optionId=audit.optionId();
        entity.createdAt=audit.createdAt();entity.createdBy=audit.createdBy();return entity;
    }
    public SelectionAudit toDomain() { return new SelectionAudit(optionId,createdAt,createdBy); }
    public static class Key implements java.io.Serializable {
        public UUID companyId;public UUID itemId;public UUID attributeId;public UUID optionId;
        public Key() {}
        public boolean equals(Object value) { return value instanceof Key key && Objects.equals(companyId,key.companyId)
                && Objects.equals(itemId,key.itemId) && Objects.equals(attributeId,key.attributeId) && Objects.equals(optionId,key.optionId); }
        public int hashCode() { return Objects.hash(companyId,itemId,attributeId,optionId); }
    }
}
