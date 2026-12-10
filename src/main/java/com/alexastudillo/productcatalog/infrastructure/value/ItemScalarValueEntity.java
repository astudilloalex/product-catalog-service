package com.alexastudillo.productcatalog.infrastructure.value;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.attribute.StoredAttributeValue;
import jakarta.persistence.*;
import java.util.*;

@Entity @Table(name="catalog_item_attribute_values") @IdClass(ItemScalarValueEntity.Key.class)
public class ItemScalarValueEntity extends ScalarValueColumns {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="catalog_item_id") public UUID itemId;
    @Id @Column(name="attribute_id") public UUID attributeId;
    public static ItemScalarValueEntity from(CompanyId company,UUID item,StoredAttributeValue value) {
        var entity=new ItemScalarValueEntity();
        entity.companyId=company.value();entity.itemId=item;entity.attributeId=value.attributeId();entity.initialize(value);
        return entity;
    }
    public StoredAttributeValue toDomain() { return toDomain(attributeId); }
    public static class Key implements java.io.Serializable {
        public UUID companyId;public UUID itemId;public UUID attributeId;
        public Key() {}
        public boolean equals(Object value) { return value instanceof Key key && Objects.equals(companyId,key.companyId)
                && Objects.equals(itemId,key.itemId) && Objects.equals(attributeId,key.attributeId); }
        public int hashCode() { return Objects.hash(companyId,itemId,attributeId); }
    }
}
