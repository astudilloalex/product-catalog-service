package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record AttributeDefinition(UUID id, CompanyId company, AttributeDetails details, boolean active, Audit audit) {
    public AttributeDefinition {
        Objects.requireNonNull(id);
        Objects.requireNonNull(company);
        Objects.requireNonNull(details);
        Objects.requireNonNull(audit);
    }
    public static AttributeDefinition create(UUID id, CompanyId company, AttributeDetails details, String actor, Instant now) {
        return new AttributeDefinition(id,company,details,true,Audit.create(actor,now));
    }
    public AttributeDefinition update(AttributeDetails changed, String actor, Instant now) {
        if (details.equals(changed)) return this;
        return new AttributeDefinition(id,company,changed,active,audit.update(actor,now));
    }
    public AttributeDefinition changeActive(boolean value,String actor,Instant now) {
        if (active == value) return this;
        return new AttributeDefinition(id,company,details,value,audit.update(actor,now));
    }
}
