package com.alexastudillo.productcatalog.domain.attribute;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record ItemAttributeConfiguration(CompanyId company,UUID itemId,UUID attributeId,ConfigurationDetails details,Audit audit) {
    public ItemAttributeConfiguration {
        Objects.requireNonNull(company);Objects.requireNonNull(itemId);Objects.requireNonNull(attributeId);
        Objects.requireNonNull(details);Objects.requireNonNull(audit);
    }
    public static ItemAttributeConfiguration create(CompanyId company,UUID itemId,UUID attributeId,ConfigurationDetails details,Audit audit) {
        return new ItemAttributeConfiguration(company,itemId,attributeId,details,audit);
    }
    public ItemAttributeConfiguration update(ConfigurationDetails desired,String actor,Instant now) {
        if (desired.equals(details)) return this;
        return new ItemAttributeConfiguration(company,itemId,attributeId,desired,audit.update(actor,now));
    }
}
