package com.alexastudillo.productcatalog.infrastructure.item;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.item.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="catalog_items")
public class CatalogItemEntity {
    @Id public UUID id;
    @Column(name="company_id", nullable=false, updatable=false) public UUID companyId;
    @Column(nullable=false, length=64) public String code;
    @Column(nullable=false, length=200) public String name;
    @Column(columnDefinition="text") public String description;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name="item_type", nullable=false, updatable=false, columnDefinition="catalog_item_type")
    public ItemType itemType;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable=false, columnDefinition="catalog_status") public CatalogStatus status;
    @Column(name="created_at", nullable=false, updatable=false) public Instant createdAt;
    @Column(name="created_by", nullable=false, updatable=false, length=255) public String createdBy;
    @Column(name="updated_at", nullable=false) public Instant updatedAt;
    @Column(name="updated_by", nullable=false, length=255) public String updatedBy;

    public static CatalogItemEntity from(CatalogItem item) {
        var entity = new CatalogItemEntity();
        entity.id = item.id();
        entity.companyId = item.company().value();
        entity.itemType = item.details().type();
        entity.createdAt = item.audit().createdAt();
        entity.createdBy = item.audit().createdBy();
        entity.apply(item);
        return entity;
    }
    public void apply(CatalogItem item) {
        code = item.details().code();
        name = item.details().name();
        description = item.details().description();
        status = item.status();
        updatedAt = item.audit().updatedAt();
        updatedBy = item.audit().updatedBy();
    }
    public CatalogItem toDomain() {
        return new CatalogItem(id, new CompanyId(companyId), new ItemDetails(code, name, description, itemType),
                status, new Audit(createdAt, createdBy, updatedAt, updatedBy));
    }
}
