package com.alexastudillo.productcatalog.application.search;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import java.util.*;

public record IdMatch(List<UUID> ids,MatchMode mode) {
    public IdMatch {
        ids=ids==null?List.of():ids;
        if(ids.size()>50 || ids.stream().anyMatch(Objects::isNull) || new HashSet<>(ids).size()!=ids.size()) {
            throw DomainViolation.invalid("INVALID_SEARCH_ID_SET");
        }
        ids=List.copyOf(ids);mode=mode==null?MatchMode.ANY:mode;
    }
    public boolean present() { return !ids.isEmpty(); }
}
