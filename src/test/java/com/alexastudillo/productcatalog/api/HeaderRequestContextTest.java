package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.domain.CompanyId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class HeaderRequestContextTest {
    private static final String FIRST = "00000000-0000-0000-0000-000000000001";
    private static final String SECOND = "00000000-0000-0000-0000-000000000002";
    private static final String PROCESS = "00000000-0000-0000-0000-000000000003";

    @Test
    void validatesScopeAndActor() {
        var context = TrustedRequestHeaders.parse(List.of(FIRST), List.of(FIRST + "," + SECOND),
                List.of("employee-42"), List.of(PROCESS));
        assertEquals(new CompanyId(UUID.fromString(FIRST)), context.companyId());
        assertEquals("employee-42", context.actor());
        assertEquals(UUID.fromString(PROCESS), context.processId());
        assertEquals(2, context.authorizedCompanies().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "operator", "00000000-0000-0000-0000-000000000001"})
    void acceptsNonBlankActorIdentifiers(String actor) {
        var parsed = TrustedRequestHeaders.parse(List.of(), List.of(FIRST), List.of(actor), List.of(PROCESS));
        assertEquals(actor, parsed.actor());
        assertNull(parsed.companyId());
        assertEquals("MISSING_COMPANY_ID", assertThrows(CatalogException.class, parsed::requireSelection).code());
    }

    @Test
    void rejectsBlankAndOversizedActors() {
        for (var actor : List.of(" ", "x".repeat(256))) {
            assertThrows(CatalogException.class, () -> TrustedRequestHeaders.parse(List.of(),List.of(FIRST),List.of(actor),List.of(PROCESS)));
        }
        assertEquals("system:importer",TrustedRequestHeaders.parse(List.of(),List.of(FIRST),List.of("system:importer"),List.of(PROCESS)).actor());
    }

    @Test
    void requiresAllExplicitCompaniesInScope() {
        var context = new HeaderRequestContext();
        var first = new CompanyId(UUID.fromString(FIRST));
        var second = new CompanyId(UUID.fromString(SECOND));
        context.initialize(TrustedRequestHeaders.parse(List.of(), List.of(FIRST), List.of("123"), List.of(PROCESS)));
        assertDoesNotThrow(() -> context.requireCompanies(List.of(first)));
        assertEquals(CatalogException.Kind.NOT_FOUND,
                assertThrows(CatalogException.class, () -> context.requireCompanies(List.of(first, second))).kind());
    }

    @Test
    void headerSelectionIsRequiredForSingleCompanyAndNarrowsAllSearches() {
        var context = new HeaderRequestContext();
        var first = new CompanyId(UUID.fromString(FIRST));
        var second = new CompanyId(UUID.fromString(SECOND));
        context.initialize(TrustedRequestHeaders.parse(List.of(), List.of(SECOND + "," + FIRST), List.of("123"), List.of(PROCESS)));
        assertEquals("MISSING_COMPANY_ID", assertThrows(CatalogException.class, context::companyId).code());
        assertEquals(List.of(first, second), context.queryCompanies());

        context.initialize(TrustedRequestHeaders.parse(List.of(SECOND), List.of(FIRST + "," + SECOND), List.of("123"), List.of(PROCESS)));
        assertEquals(second, context.companyId());
        assertEquals(List.of(second), context.queryCompanies());
        assertEquals(CatalogException.Kind.NOT_FOUND,
                assertThrows(CatalogException.class, () -> context.requireCompany(first)).kind());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "invalid", "0-0-0-0-1", "*"})
    void rejectsInvalidScope(String value) {
        assertThrows(CatalogException.class, () ->
                TrustedRequestHeaders.parse(List.of(), List.of(value), List.of("123"), List.of(PROCESS)));
    }

    @Test
    void rejectsDuplicateHeaderAndOutOfScopeSelection() {
        assertThrows(CatalogException.class, () ->
                TrustedRequestHeaders.parse(List.of(FIRST, FIRST), List.of(FIRST), List.of("123"), List.of(PROCESS)));
        assertThrows(CatalogException.class, () ->
                TrustedRequestHeaders.parse(List.of(SECOND), List.of(FIRST), List.of("123"), List.of(PROCESS)));
    }
}
