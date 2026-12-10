package com.alexastudillo.productcatalog.domain.item;

import com.alexastudillo.productcatalog.domain.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CatalogItemTest {
    private final CompanyId company = new CompanyId(new UUID(0,1));
    private final UUID id = new UUID(0,2);
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @Test void createsEveryTypeInDraftWithNormalizedCode() {
        for (var type : ItemType.values()) {
            var item = CatalogItem.create(id, company, new ItemDetails(" CODE ", "Item", "desc", type), "operator", now);
            assertEquals("CODE", item.details().code());
            assertEquals(CatalogStatus.DRAFT, item.status());
            assertEquals("operator", item.audit().createdBy());
        }
    }

    @Test void noOpPreservesAuditAndExplicitNullClearsDescription() {
        var original = CatalogItem.create(id, company, new ItemDetails("CODE", "Item", "desc", ItemType.SERVICE), "operator", now);
        assertSame(original, original.update(original.details(), "another", now.plusSeconds(1)));
        var changed = original.update(new ItemDetails("CODE", "Item", null, ItemType.SERVICE), "another", now.plusSeconds(1));
        assertNull(changed.details().description());
        assertEquals(original.audit().createdAt(), changed.audit().createdAt());
        assertEquals("another", changed.audit().updatedBy());
    }

    @Test void rejectsInvalidOrImmutableChanges() {
        assertThrows(DomainViolation.class, () -> new ItemDetails(" ", "Item", null, ItemType.SERVICE));
        var item = CatalogItem.create(id, company, new ItemDetails("CODE", "Item", null, ItemType.SERVICE), "actor", now);
        assertThrows(DomainViolation.class, () -> item.update(new ItemDetails("CODE", "Item", null, ItemType.DIGITAL_PRODUCT), "actor", now));
        var active = new CatalogItem(item.id(), item.company(), item.details(), CatalogStatus.ACTIVE, item.audit());
        assertThrows(DomainViolation.class, () -> active.update(new ItemDetails("NEW", "Item", null, ItemType.SERVICE), "actor", now));
        var archived = new CatalogItem(item.id(), item.company(), item.details(), CatalogStatus.ARCHIVED, item.audit());
        assertThrows(DomainViolation.class, () -> archived.update(new ItemDetails("CODE", "New", null, ItemType.SERVICE), "actor", now));
    }
}
