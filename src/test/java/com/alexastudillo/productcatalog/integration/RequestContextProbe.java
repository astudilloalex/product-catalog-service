package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.RequestContext;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

/** Test-only route exercising CDI and request metadata end to end. */
@Path("/test/request-context")
public class RequestContextProbe {
    @Inject
    RequestContext context;

    @GET
    public String company() {
        return context.companyId().value().toString();
    }
}
