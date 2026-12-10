package com.alexastudillo.productcatalog.infrastructure.brand;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.brand.ItemBrandLink;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity @Table(name="catalog_item_brands") @IdClass(ItemBrandEntity.Key.class)
public class ItemBrandEntity {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="catalog_item_id") public UUID itemId;
    @Id @Column(name="brand_id") public UUID brandId;
    @Column(name="created_at",nullable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,length=255) public String createdBy;
    public static ItemBrandEntity from(CompanyId company,UUID item,ItemBrandLink link) {
        var entity=new ItemBrandEntity();
        entity.companyId=company.value(); entity.itemId=item; entity.brandId=link.brandId();
        entity.createdAt=link.createdAt(); entity.createdBy=link.createdBy();
        return entity;
    }
    public ItemBrandLink toDomain() { return new ItemBrandLink(brandId,createdAt,createdBy); }
    public static class Key implements java.io.Serializable {
        public UUID companyId; public UUID itemId; public UUID brandId;
        public Key() {}
        @Override public boolean equals(Object object) {
            return object instanceof Key key && Objects.equals(companyId,key.companyId)
                    && Objects.equals(itemId,key.itemId) && Objects.equals(brandId,key.brandId);
        }
        @Override public int hashCode() { return Objects.hash(companyId,itemId,brandId); }
    }
}
