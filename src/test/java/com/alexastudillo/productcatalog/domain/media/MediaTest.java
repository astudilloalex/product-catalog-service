package com.alexastudillo.productcatalog.domain.media;

import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MediaTest {
    @Test void opaqueReferencesAreBoundedAndNeverParsedOrDereferenced() {
        var details=new MediaDetails(" opaque:asset/123 ","alt",0);
        assertEquals("opaque:asset/123",details.mediaReference());
        assertDoesNotThrow(()->new MediaDetails("https://unavailable.invalid/file",null,0));
        assertThrows(DomainViolation.class,()->new MediaDetails(" ",null,0));
        assertThrows(DomainViolation.class,()->new MediaDetails("x".repeat(2049),null,0));
        assertThrows(DomainViolation.class,()->new MediaDetails("asset","x".repeat(256),0));
        assertThrows(DomainViolation.class,()->new MediaDetails("asset",null,-1));
    }
    @Test void reorderRequiresCompleteDistinctSetAndPreservesNoopAudit() {
        var one=new UUID(0,1);var two=new UUID(0,2);
        assertThrows(DomainViolation.class,()->MediaOrder.validate(Set.of(one,two),List.of(one)));
        assertThrows(DomainViolation.class,()->MediaOrder.validate(Set.of(one,two),List.of(one,one)));
        assertDoesNotThrow(()->MediaOrder.validate(Set.of(one,two),List.of(two,one)));
        var now=Instant.parse("2026-01-01T00:00:00Z");
        var media=CatalogMedia.create(one,new CompanyId(new UUID(0,3)),new UUID(0,4),null,new MediaDetails("asset",null,0),"actor",now);
        assertSame(media,media.update(media.details(),"other",now.plusSeconds(1)));
        assertEquals("actor",media.update(new MediaDetails("asset","alt",1),"other",now.plusSeconds(1)).audit().createdBy());
    }
}
