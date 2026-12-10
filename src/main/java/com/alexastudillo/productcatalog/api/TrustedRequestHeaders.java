package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.domain.CompanyId;
import java.util.*;

record TrustedRequestHeaders(CompanyId companyId, Set<CompanyId> authorizedCompanies,
                             String actor, UUID processId) implements RequestContext {
    static TrustedRequestHeaders parse(List<String> company, List<String> allowed, List<String> actor, List<String> process) {
        var scope = parseScope(single(allowed, "INVALID_COMPANY_SCOPE", false));
        var selected = single(company, "INVALID_COMPANY_ID", true);
        var selectedId = selected == null ? null : new CompanyId(canonicalUuid(selected, "INVALID_COMPANY_ID"));
        if (selectedId != null && !scope.contains(selectedId)) throw CatalogException.notFound();
        var user = single(actor, "INVALID_USER_ID", false);
        if (user.isBlank() || user.length() > 255 || user.codePoints().anyMatch(Character::isISOControl)) throw CatalogException.invalid("INVALID_USER_ID");
        return new TrustedRequestHeaders(selectedId, scope, user,
                canonicalUuid(single(process, "INVALID_PROCESS_ID", false), "INVALID_PROCESS_ID"));
    }

    private static Set<CompanyId> parseScope(String value) {
        if (value.length() > 3699) throw CatalogException.invalid("INVALID_COMPANY_SCOPE");
        var values = value.split(",", -1);
        var companies = new HashSet<CompanyId>();
        for (var id : values) {
            if (!companies.add(new CompanyId(canonicalUuid(id, "INVALID_COMPANY_SCOPE")))) {
                throw CatalogException.invalid("INVALID_COMPANY_SCOPE");
            }
        }
        return Set.copyOf(companies);
    }

    private static String single(List<String> values, String code, boolean optional) {
        if ((values == null || values.isEmpty()) && optional) return null;
        if (values == null || values.size() != 1 || values.getFirst() == null) {
            throw CatalogException.invalid(code);
        }
        return values.getFirst();
    }

    static UUID canonicalUuid(String value, String code) {
        try {
            var uuid = UUID.fromString(value);
            if (uuid.toString().equals(value)) return uuid;
        } catch (IllegalArgumentException ignored) {
            // Map malformed identifiers to a stable error.
        }
        throw CatalogException.invalid(code);
    }

    CompanyId requireSelection() {
        if (companyId == null) throw CatalogException.invalid("MISSING_COMPANY_ID");
        return companyId;
    }

    List<CompanyId> queryCompanies() {
        if (companyId != null) return List.of(companyId);
        return authorizedCompanies.stream().sorted(Comparator.comparing(CompanyId::value)).toList();
    }
}
