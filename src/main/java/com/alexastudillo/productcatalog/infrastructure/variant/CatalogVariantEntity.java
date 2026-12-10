package com.alexastudillo.productcatalog.infrastructure.variant;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.variant.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="catalog_item_variants")
public class CatalogVariantEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(name="catalog_item_id",nullable=false,updatable=false) public UUID itemId;
    @Column(nullable=false,length=100) public String sku;
    @Column(length=200) public String name;
    @Column(name="unit_of_measure_code",nullable=false,length=16) public String unitOfMeasureCode;
    @Column(name="content_quantity",precision=24,scale=8) public BigDecimal contentQuantity;
    @Column(name="content_unit_of_measure_code",length=16) public String contentUnitOfMeasureCode;
    @Column(name="combination_key",nullable=false,length=64) public String combinationKey;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name="status",nullable=false,columnDefinition="catalog_status") public CatalogStatus status;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static CatalogVariantEntity from(CatalogVariant value) {
        var entity=new CatalogVariantEntity();
        entity.id=value.id();entity.companyId=value.company().value();entity.itemId=value.itemId();
        entity.createdAt=value.audit().createdAt();entity.createdBy=value.audit().createdBy();entity.apply(value);
        return entity;
    }
    public void apply(CatalogVariant value) {
        var d=value.details();sku=d.sku();name=d.name();unitOfMeasureCode=d.unitOfMeasureCode();
        contentQuantity=d.contentQuantity();contentUnitOfMeasureCode=d.contentUnitOfMeasureCode();
        combinationKey=value.combinationKey();status=value.status();
        updatedAt=value.audit().updatedAt();updatedBy=value.audit().updatedBy();
    }
    public CatalogVariant toDomain() {
        return new CatalogVariant(id,new CompanyId(companyId),itemId,new VariantDetails(sku,name,unitOfMeasureCode,contentQuantity,contentUnitOfMeasureCode),
                combinationKey,status,new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
