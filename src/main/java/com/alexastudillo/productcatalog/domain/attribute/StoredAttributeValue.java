package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

public record StoredAttributeValue(UUID attributeId,AttributeValue value,Audit audit,List<SelectionAudit> selections) {
    public StoredAttributeValue {
        Objects.requireNonNull(attributeId);Objects.requireNonNull(value);
        selections=List.copyOf(selections);
        if (value instanceof AttributeValue.MultiSelect multi) {
            var selected=selections.stream().map(SelectionAudit::optionId).collect(java.util.stream.Collectors.toSet());
            if (audit!=null || !selected.equals(multi.value()) || selected.size()!=selections.size() || selected.isEmpty()) {
                throw DomainViolation.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
            }
        } else if (audit==null || !selections.isEmpty()) throw DomainViolation.conflict("ATTRIBUTE_VALUE_STORAGE_CONFLICT");
    }
    public static StoredAttributeValue change(UUID attributeId,StoredAttributeValue before,AttributeValue desired,String actor,Instant now) {
        if (desired==null) return null;
        if (desired instanceof AttributeValue.MultiSelect multi) return selected(attributeId,before,multi,actor,now);
        var audit=before==null?Audit.create(actor,now):before.audit().update(actor,now);
        return new StoredAttributeValue(attributeId,desired,audit,List.of());
    }
    private static StoredAttributeValue selected(UUID attributeId,StoredAttributeValue before,AttributeValue.MultiSelect value,String actor,Instant now) {
        var retained=new HashMap<UUID,SelectionAudit>();
        if (before!=null) before.selections().forEach(selection -> retained.put(selection.optionId(),selection));
        var stamp=now.truncatedTo(ChronoUnit.MICROS);
        var selections=value.value().stream().map(id -> retained.getOrDefault(id,new SelectionAudit(id,stamp,actor))).toList();
        return new StoredAttributeValue(attributeId,value,null,selections);
    }
}
