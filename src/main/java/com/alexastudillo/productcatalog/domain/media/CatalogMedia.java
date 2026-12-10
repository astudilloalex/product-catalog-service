package com.alexastudillo.productcatalog.domain.media;

import com.alexastudillo.productcatalog.domain.*;
import java.time.Instant;
import java.util.*;

public record CatalogMedia(UUID id,CompanyId company,UUID itemId,UUID variantId,MediaDetails details,Audit audit) {
    public CatalogMedia {
        Objects.requireNonNull(id);Objects.requireNonNull(company);Objects.requireNonNull(itemId);
        Objects.requireNonNull(details);Objects.requireNonNull(audit);
    }
    public static CatalogMedia create(UUID id,CompanyId company,UUID item,UUID variant,MediaDetails details,String actor,Instant now) {
        return new CatalogMedia(id,company,item,variant,details,Audit.create(actor,now));
    }
    public CatalogMedia update(MediaDetails desired,String actor,Instant now) {
        if(details.equals(desired)) return this;
        return new CatalogMedia(id,company,itemId,variantId,desired,audit.update(actor,now));
    }
    public CatalogMedia reorder(int order,String actor,Instant now) {
        return update(new MediaDetails(details.mediaReference(),details.altText(),order),actor,now);
    }
}
