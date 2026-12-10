package com.alexastudillo.productcatalog.application;

import com.alexastudillo.productcatalog.domain.CompanyId;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SharedPoliciesTest {
    @Test
    void normalizesCodesAndBoundsPagination() {
        assertEquals("AbC", CodePolicy.normalize(" AbC ", 3));
        assertThrows(CatalogException.class, () -> CodePolicy.normalize(" ", 3));
        assertThrows(CatalogException.class, () -> CodePolicy.normalize("ABCD", 3));
        assertEquals(40, new PageRequest(2, 20).offset());
        assertThrows(CatalogException.class, () -> new PageRequest(0, 101));
        assertThrows(CatalogException.class, () -> new PageRequest(Integer.MAX_VALUE, 2));
    }

    @Test
    void auditUsesApplicationClockAndActor() {
        var time = Instant.parse("2026-01-01T00:00:00Z");
        var original = AuditMetadata.create(() -> time, new FakeContext("123"));
        var changed = original.update(() -> time.plusSeconds(1), new FakeContext("owner"));
        assertEquals(time, changed.createdAt());
        assertEquals("123", changed.createdBy());
        assertEquals("owner", changed.updatedBy());
        assertThrows(CatalogException.class, () -> original.update(() -> time.minusSeconds(1), new FakeContext("owner")));
        assertThrows(CatalogException.class, () -> AuditMetadata.create(() -> time, new FakeContext(" ")));
    }

    record FakeContext(String actor) implements RequestContext {
        public CompanyId companyId() { return new CompanyId(new UUID(0, 1)); }
        public Set<CompanyId> authorizedCompanies() { return Set.of(companyId()); }
        public UUID processId() { return new UUID(0, 2); }
    }
}
