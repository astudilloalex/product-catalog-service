package com.alexastudillo.productcatalog.infrastructure.barcode;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.barcode.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="catalog_variant_barcodes")
public class CatalogBarcodeEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(name="variant_id",nullable=false,updatable=false) public UUID variantId;
    @Column(nullable=false,length=100,updatable=false) public String barcode;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name="barcode_type",nullable=false,updatable=false,columnDefinition="barcode_type") public BarcodeType barcodeType;
    @Column(name="is_active",nullable=false) public boolean active;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static CatalogBarcodeEntity from(CatalogBarcode value) {
        var entity=new CatalogBarcodeEntity();
        entity.id=value.id();entity.companyId=value.company().value();entity.variantId=value.variantId();
        entity.barcode=value.identity().barcode();entity.barcodeType=value.identity().type();
        entity.createdAt=value.audit().createdAt();entity.createdBy=value.audit().createdBy();entity.apply(value);return entity;
    }
    public void apply(CatalogBarcode value) {
        active=value.active();updatedAt=value.audit().updatedAt();updatedBy=value.audit().updatedBy();
    }
    public CatalogBarcode toDomain() {
        return new CatalogBarcode(id,new CompanyId(companyId),variantId,new BarcodeIdentity(barcode,barcodeType),
                active,new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
