package com.alexastudillo.productcatalog.infrastructure.attribute;

import com.alexastudillo.productcatalog.domain.*;
import com.alexastudillo.productcatalog.domain.attribute.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="attribute_definitions")
public class AttributeDefinitionEntity {
    @Id public UUID id;
    @Column(name="company_id",nullable=false,updatable=false) public UUID companyId;
    @Column(nullable=false,length=64) public String code;
    @Column(nullable=false,length=150) public String name;
    @Column(columnDefinition="text") public String description;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name="data_type",columnDefinition="attribute_data_type",nullable=false) public AttributeDataType dataType;
    @Column(name="unit_of_measure_code",length=16) public String unitOfMeasureCode;
    @Column(name="is_active",nullable=false) public boolean active;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;
    public static AttributeDefinitionEntity from(AttributeDefinition value) {
        var entity=new AttributeDefinitionEntity();
        entity.id=value.id();entity.companyId=value.company().value();
        entity.createdAt=value.audit().createdAt();entity.createdBy=value.audit().createdBy();
        entity.apply(value);return entity;
    }
    public void apply(AttributeDefinition value) {
        var details=value.details();
        code=details.code();name=details.name();description=details.description();
        dataType=details.dataType();unitOfMeasureCode=details.unitOfMeasureCode();active=value.active();
        updatedAt=value.audit().updatedAt();updatedBy=value.audit().updatedBy();
    }
    public AttributeDefinition toDomain() {
        return new AttributeDefinition(id,new CompanyId(companyId),new AttributeDetails(code,name,description,dataType,unitOfMeasureCode),
                active,new Audit(createdAt,createdBy,updatedAt,updatedBy));
    }
}
