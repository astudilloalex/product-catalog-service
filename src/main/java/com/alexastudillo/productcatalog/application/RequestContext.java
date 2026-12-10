package com.alexastudillo.productcatalog.application;

import com.alexastudillo.productcatalog.domain.CompanyId;
import java.util.Set;
import java.util.UUID;

/** Business request metadata supplied by the trusted boundary. */
public interface RequestContext {
    CompanyId companyId();
    Set<CompanyId> authorizedCompanies();
    String actor();
    UUID processId();
}
