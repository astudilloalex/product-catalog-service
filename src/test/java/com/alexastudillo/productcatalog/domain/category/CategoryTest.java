package com.alexastudillo.productcatalog.domain.category;

import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CategoryTest {
    private final UUID id = new UUID(0,1);
    private final CompanyId company = new CompanyId(new UUID(0,2));
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @Test void createsRootAndChildAndRejectsInvalidDetails() {
        var root = CatalogCategory.create(id, company, new CategoryDetails(" ROOT ", "Root", null, null, 0), "actor", now);
        assertEquals("ROOT", root.details().code());
        assertTrue(root.active());
        assertNull(root.details().parentId());
        assertThrows(DomainViolation.class, () -> new CategoryDetails("A","A",null,null,-1));
        assertThrows(DomainViolation.class, () -> root.update(new CategoryDetails("A","A",null,id,0),"actor",now));
    }

    @Test void detectsIndirectCyclesAndExcessiveDepth() {
        assertThrows(DomainViolation.class, () -> CategoryHierarchy.validateMove(id,List.of(new UUID(0,3),id)));
        assertThrows(DomainViolation.class, () -> CategoryHierarchy.validateMove(id,java.util.stream.IntStream.range(3,68).mapToObj(i -> new UUID(0,i)).toList()));
        assertDoesNotThrow(() -> CategoryHierarchy.validateMove(id,List.of(new UUID(0,3),new UUID(0,4))));
    }

    @Test void inactiveCategoryRetainsParentAndNoopPreservesAudit() {
        var category = CatalogCategory.create(id,company,new CategoryDetails("A","A",null,new UUID(0,3),0),"actor",now);
        var inactive = category.changeActive(false,"other",now.plusSeconds(1));
        assertFalse(inactive.active());
        assertEquals(category.details(),inactive.details());
        assertSame(inactive,inactive.changeActive(false,"another",now.plusSeconds(2)));
    }
}
