package com.alexastudillo.productcatalog.api.value;

import com.alexastudillo.productcatalog.domain.Audit;
import com.alexastudillo.productcatalog.domain.attribute.*;
import java.time.Instant;
import java.util.*;

public record AttributeValueResponse(UUID attributeId,ValuePayload value,AuditResponse audit,List<SelectionResponse> selections) {
    public record ValuePayload(AttributeDataType type,Object value) {
        static ValuePayload from(AttributeValue value) { return new ValuePayload(value.type(),value.wireValue()); }
    }
    public record AuditResponse(Instant createdAt,String createdBy,Instant updatedAt,String updatedBy) {
        static AuditResponse from(Audit audit) { return audit==null?null:new AuditResponse(audit.createdAt(),audit.createdBy(),audit.updatedAt(),audit.updatedBy()); }
    }
    public record SelectionResponse(UUID optionId,Instant createdAt,String createdBy) {
        static SelectionResponse from(SelectionAudit value) { return new SelectionResponse(value.optionId(),value.createdAt(),value.createdBy()); }
    }
    public static AttributeValueResponse from(StoredAttributeValue value) {
        if (value==null) return null;
        return new AttributeValueResponse(value.attributeId(),ValuePayload.from(value.value()),AuditResponse.from(value.audit()),
                value.selections().stream().map(SelectionResponse::from).toList());
    }
}
