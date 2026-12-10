package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.domain.CompanyId;
import jakarta.enterprise.context.RequestScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.HttpHeaders;

import java.util.UUID;

@RequestScoped
public class HeaderRequestContext implements RequestContext {
    static final String COMPANY_HEADER = "X-Company-Id";

    @Inject
    HttpHeaders headers;

    @Override
    public CompanyId companyId() {
        var value = headers.getHeaderString(COMPANY_HEADER);
        try {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Missing company header");
            }
            var id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException("Invalid company header");
            }
            return new CompanyId(id);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("A valid X-Company-Id header is required");
        }
    }
}
