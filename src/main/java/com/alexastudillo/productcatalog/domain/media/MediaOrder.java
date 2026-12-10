package com.alexastudillo.productcatalog.domain.media;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import java.util.*;

public final class MediaOrder {
    public static final int MAX_ITEMS=1000;
    private MediaOrder() {}
    public static void validate(Set<UUID> existing,List<UUID> requested) {
        if(requested==null || requested.size()>MAX_ITEMS || requested.stream().anyMatch(Objects::isNull)) {
            throw DomainViolation.invalid("INVALID_MEDIA_ORDER");
        }
        var ids=new HashSet<>(requested);
        if(ids.size()!=requested.size()) throw DomainViolation.invalid("DUPLICATE_MEDIA_ID");
        if(!ids.equals(existing)) throw DomainViolation.conflict("MEDIA_ORDER_SET_MISMATCH");
    }
}
