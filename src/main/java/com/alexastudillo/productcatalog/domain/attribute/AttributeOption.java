package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record AttributeOption(UUID id,CompanyId company,UUID attributeId,OptionDetails details,boolean active,Audit audit) {
    public AttributeOption {
        Objects.requireNonNull(id);Objects.requireNonNull(company);Objects.requireNonNull(attributeId);
        Objects.requireNonNull(details);Objects.requireNonNull(audit);
    }
    public static AttributeOption create(UUID id,AttributeDefinition definition,OptionDetails details,String actor,Instant now) {
        AttributeRules.requireSelect(definition.details().dataType());
        if (!definition.active()) throw DomainViolation.conflict("INACTIVE_ATTRIBUTE");
        return new AttributeOption(id,definition.company(),definition.id(),details,true,Audit.create(actor,now));
    }
    public AttributeOption update(OptionDetails changed,String actor,Instant now) {
        if (details.equals(changed)) return this;
        return new AttributeOption(id,company,attributeId,changed,active,audit.update(actor,now));
    }
    public AttributeOption changeActive(boolean value,String actor,Instant now) {
        if (value==active) return this;
        return new AttributeOption(id,company,attributeId,details,value,audit.update(actor,now));
    }
}
