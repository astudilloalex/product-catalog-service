package com.alexastudillo.productcatalog.infrastructure.attribute;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="attribute_options")
public class AttributeOptionEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(name="attribute_id",nullable=false,updatable=false) public UUID attributeId;
    @Column(nullable=false,length=64) public String code;
    @Column(nullable=false,length=150) public String label;
    @Column(columnDefinition="text") public String description;
    @Column(name="sort_order",nullable=false) public int sortOrder;
    @Column(name="is_active",nullable=false) public boolean active;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static AttributeOptionEntity from(AttributeOption value) {
        var entity=new AttributeOptionEntity();
        entity.id=value.id();entity.companyId=value.company().value();entity.attributeId=value.attributeId();
        entity.createdAt=value.audit().createdAt();entity.createdBy=value.audit().createdBy();
        entity.apply(value);return entity;
    }
    public void apply(AttributeOption value) {
        var details=value.details();
        code=details.code();label=details.label();description=details.description();sortOrder=details.sortOrder();active=value.active();
        updatedAt=value.audit().updatedAt();updatedBy=value.audit().updatedBy();
    }
    public AttributeOption toDomain() {
        return new AttributeOption(id,new CompanyId(companyId),attributeId,new OptionDetails(code,label,description,sortOrder),
                active,new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
