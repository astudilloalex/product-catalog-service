package com.alexastudillo.productcatalog.infrastructure.category;

import com.alexastudillo.productcatalog.domain.CompanyId;
import com.alexastudillo.productcatalog.domain.category.ItemCategoryLink;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity @Table(name="catalog_item_categories") @IdClass(ItemCategoryEntity.Key.class)
public class ItemCategoryEntity {
    @Id @Column(name="company_id") public UUID companyId;
    @Id @Column(name="catalog_item_id") public UUID itemId;
    @Id @Column(name="category_id") public UUID categoryId;
    @Column(name="created_at",nullable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,length=255) public String createdBy;
    public static ItemCategoryEntity from(CompanyId company,UUID item,ItemCategoryLink link) {
        var entity=new ItemCategoryEntity();
        entity.companyId=company.value(); entity.itemId=item; entity.categoryId=link.categoryId();
        entity.createdAt=link.createdAt(); entity.createdBy=link.createdBy();
        return entity;
    }
    public ItemCategoryLink toDomain() { return new ItemCategoryLink(categoryId,createdAt,createdBy); }
    public static class Key implements java.io.Serializable {
        public UUID companyId; public UUID itemId; public UUID categoryId;
        public Key() {}
        @Override public boolean equals(Object object) {
            return object instanceof Key key && Objects.equals(companyId,key.companyId)
                    && Objects.equals(itemId,key.itemId) && Objects.equals(categoryId,key.categoryId);
        }
        @Override public int hashCode() { return Objects.hash(companyId,itemId,categoryId); }
    }
}
