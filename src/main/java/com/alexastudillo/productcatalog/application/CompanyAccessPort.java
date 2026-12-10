package com.alexastudillo.productcatalog.application;

import com.alexastudillo.productcatalog.domain.CompanyId;
import java.util.Collection;

public interface CompanyAccessPort {
    void requireCompany(CompanyId companyId);
    default void requireCompanies(Collection<CompanyId> companyIds) {
        if (companyIds == null || companyIds.isEmpty() || companyIds.size() > 100) {
            throw CatalogException.invalid("INVALID_COMPANY_SCOPE");
        }
        companyIds.forEach(this::requireCompany);
    }
}
