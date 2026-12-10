package com.alexastudillo.productcatalog.infrastructure.brand;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.brand.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="catalog_brands")
public class CatalogBrandEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(nullable=false,length=64) public String code;
    @Column(nullable=false,length=150) public String name;
    @Column(columnDefinition="text") public String description;
    @Column(name="logo_reference",columnDefinition="text") public String logoReference;
    @Column(name="website_url",length=500) public String websiteUrl;
    @Column(name="is_active",nullable=false) public boolean active;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static CatalogBrandEntity from(CatalogBrand brand) {
        var entity=new CatalogBrandEntity();
        entity.id=brand.id();entity.companyId=brand.company().value();
        entity.createdAt=brand.audit().createdAt();entity.createdBy=brand.audit().createdBy();
        entity.apply(brand);return entity;
    }
    public void apply(CatalogBrand brand) {
        var details=brand.details();
        code=details.code();name=details.name();description=details.description();
        logoReference=details.logoReference();websiteUrl=details.websiteUrl();active=brand.active();
        updatedAt=brand.audit().updatedAt();updatedBy=brand.audit().updatedBy();
    }
    public CatalogBrand toDomain() {
        return new CatalogBrand(id,new CompanyId(companyId),new BrandDetails(code,name,description,logoReference,websiteUrl),
                active,new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
