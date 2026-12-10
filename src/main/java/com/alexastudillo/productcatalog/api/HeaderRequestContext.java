package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.CatalogException;
import com.alexastudillo.productcatalog.application.CompanyAccessPort;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.domain.CompanyId;
import jakarta.enterprise.context.RequestScoped;
import java.util.List;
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
    @Override public CompanyId companyId() { return current().requireSelection(); }
    public List<CompanyId> queryCompanies() { return current().queryCompanies(); }
    @Override public Set<CompanyId> authorizedCompanies() { return current().authorizedCompanies(); }
    @Override public String actor() { return current().actor(); }
    @Override public UUID processId() { return current().processId(); }
    @Override public void requireCompany(CompanyId companyId) {
        var parsed = current();
        if (!parsed.authorizedCompanies().contains(companyId)
                || (parsed.companyId() != null && !parsed.companyId().equals(companyId))) {
            throw CatalogException.notFound();
        }
    }
}
