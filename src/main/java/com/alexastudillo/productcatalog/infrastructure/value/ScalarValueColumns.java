package com.alexastudillo.productcatalog.infrastructure.value;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.domain.Audit;
import com.alexastudillo.productcatalog.domain.attribute.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;

@MappedSuperclass
public abstract class ScalarValueColumns {
    @Column(name="text_value",columnDefinition="text") public String textValue;
    @Column(name="integer_value") public Long integerValue;
    @Column(name="decimal_value",precision=24,scale=8) public BigDecimal decimalValue;
    @Column(name="boolean_value") public Boolean booleanValue;
    @Column(name="date_value") public LocalDate dateValue;
    @Column(name="option_id") public UUID optionId;
    @Column(name="created_at",nullable=false,updatable=false) public Instant createdAt;
    @Column(name="created_by",nullable=false,updatable=false,length=255) public String createdBy;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Column(name="updated_by",nullable=false,length=255) public String updatedBy;

    public void initialize(StoredAttributeValue value) {
        createdAt=value.audit().createdAt();createdBy=value.audit().createdBy();apply(value);
    }
    public void apply(StoredAttributeValue stored) {
        textValue=null;integerValue=null;decimalValue=null;booleanValue=null;dateValue=null;optionId=null;
        switch (stored.value()) {
            case AttributeValue.TextValue value -> textValue=value.value();
            case AttributeValue.IntegerValue value -> integerValue=value.value();
            case AttributeValue.DecimalValue value -> decimalValue=value.value();
            case AttributeValue.BooleanValue value -> booleanValue=value.value();
            case AttributeValue.DateValue value -> dateValue=value.value();
            case AttributeValue.SingleSelect value -> optionId=value.value();
            case AttributeValue.MultiSelect ignored -> throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
        }
        updatedAt=stored.audit().updatedAt();updatedBy=stored.audit().updatedBy();
    }
    protected StoredAttributeValue toDomain(UUID attributeId) {
        return new StoredAttributeValue(attributeId,scalar(),new Audit(createdAt,createdBy,updatedAt,updatedBy),List.of());
    }
    private AttributeValue scalar() {
        if (Stream.of(textValue,integerValue,decimalValue,booleanValue,dateValue,optionId).filter(Objects::nonNull).count()!=1) {
            throw CatalogException.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
        }
        if (textValue!=null) return new AttributeValue.TextValue(textValue);
        if (integerValue!=null) return new AttributeValue.IntegerValue(integerValue);
        if (decimalValue!=null) return new AttributeValue.DecimalValue(decimalValue);
        if (booleanValue!=null) return new AttributeValue.BooleanValue(booleanValue);
        if (dateValue!=null) return new AttributeValue.DateValue(dateValue);
        return new AttributeValue.SingleSelect(optionId);
    }
}
