package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.CompanyAccessPort;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.domain.CompanyId;
import jakarta.enterprise.context.RequestScoped;
import java.util.Set;
import java.util.UUID;

@RequestScoped
public class HeaderRequestContext implements RequestContext, CompanyAccessPort {
    private TrustedRequestHeaders context;

    void initialize(TrustedRequestHeaders value) { context = value; }
    private TrustedRequestHeaders current() {
        if (context == null) throw CatalogException.invalid("MISSING_REQUEST_CONTEXT");
        return context;
    }
    @Override public CompanyId companyId() {
        var company = current().companyId();
        if (company == null) throw CatalogException.invalid("MISSING_COMPANY_ID");
        return company;
    }
    @Override public Set<CompanyId> authorizedCompanies() { return current().authorizedCompanies(); }
    @Override public String actor() { return current().actor(); }
    @Override public UUID processId() { return current().processId(); }
    @Override public void requireCompany(CompanyId companyId) {
        if (!authorizedCompanies().contains(companyId)) throw CatalogException.notFound();
    }
}
