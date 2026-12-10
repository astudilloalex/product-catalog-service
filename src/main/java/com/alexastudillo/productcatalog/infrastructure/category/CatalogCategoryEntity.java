package com.alexastudillo.productcatalog.infrastructure.category;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.category.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="catalog_categories")
public class CatalogCategoryEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(name="parent_id") public UUID parentId;
    @Column(nullable=false,length=64) public String code;
    @Column(nullable=false,length=150) public String name;
    @Column(columnDefinition="text") public String description;
    @Column(name="is_active",nullable=false) public boolean active;
    @Column(name="sort_order",nullable=false) public int sortOrder;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static CatalogCategoryEntity from(CatalogCategory category) {
        var entity = new CatalogCategoryEntity();
        entity.id=category.id(); entity.companyId=category.company().value();
        entity.createdAt=category.audit().createdAt(); entity.createdBy=category.audit().createdBy();
        entity.apply(category);
        return entity;
    }
    public void apply(CatalogCategory category) {
        var details=category.details();
        parentId=details.parentId(); code=details.code(); name=details.name();
        description=details.description(); sortOrder=details.sortOrder(); active=category.active();
        updatedAt=category.audit().updatedAt(); updatedBy=category.audit().updatedBy();
    }
    public CatalogCategory toDomain() {
        return new CatalogCategory(id,new CompanyId(companyId),new CategoryDetails(code,name,description,parentId,sortOrder),
                active,new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
