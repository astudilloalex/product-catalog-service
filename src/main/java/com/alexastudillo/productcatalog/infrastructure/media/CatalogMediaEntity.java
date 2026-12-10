package com.alexastudillo.productcatalog.infrastructure.media;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.media.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="catalog_item_media")
public class CatalogMediaEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(name="catalog_item_id",nullable=false,updatable=false) public UUID itemId;
    @Column(name="variant_id",updatable=false) public UUID variantId;
    @Column(name="media_reference",nullable=false,columnDefinition="text") public String mediaReference;
    @Column(name="alt_text",length=255) public String altText;
    @Column(name="sort_order",nullable=false) public int sortOrder;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static CatalogMediaEntity from(CatalogMedia value) {
        var entity=new CatalogMediaEntity();
        entity.id=value.id();entity.companyId=value.company().value();entity.itemId=value.itemId();entity.variantId=value.variantId();
        entity.createdAt=value.audit().createdAt();entity.createdBy=value.audit().createdBy();entity.apply(value);return entity;
    }
    public void apply(CatalogMedia value) {
        var d=value.details();mediaReference=d.mediaReference();altText=d.altText();sortOrder=d.sortOrder();
        updatedAt=value.audit().updatedAt();updatedBy=value.audit().updatedBy();
    }
    public CatalogMedia toDomain() {
        return new CatalogMedia(id,new CompanyId(companyId),itemId,variantId,new MediaDetails(mediaReference,altText,sortOrder),
                new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
