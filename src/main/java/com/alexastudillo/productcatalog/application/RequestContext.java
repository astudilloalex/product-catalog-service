package com.alexastudillo.productcatalog.application;

import com.alexastudillo.productcatalog.domain.CompanyId;

/** Business request metadata supplied by the trusted boundary. */
public interface RequestContext {
    CompanyId companyId();
}
