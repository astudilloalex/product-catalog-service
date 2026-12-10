package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.domain.CompanyId;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.*;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logmanager.MDC;

@Provider
@Priority(Priorities.AUTHORIZATION)
public class RequestContextFilter implements ContainerRequestFilter, ContainerResponseFilter {
    @Inject HeaderRequestContext context;

    @Override
    public void filter(ContainerRequestContext request) {
        var path = request.getUriInfo().getPath();
        if (!path.startsWith("v1/") && !path.startsWith("/v1/")) return;
        var headers = request.getHeaders();
        var process = headers.get("Process-Id");
        if (process != null && process.size() == 1) {
            var processId = TrustedRequestHeaders.canonicalUuid(process.getFirst(), "INVALID_PROCESS_ID");
            request.setProperty("catalog.processId", processId.toString());
        }
        var parsed = TrustedRequestHeaders.parse(headers.get("Company-Id"), headers.get("Authorized-Company-Ids"),
                headers.get("User-Id"), headers.get("Process-Id"));
        request.setProperty("catalog.processId", parsed.processId().toString());
        var parameters = request.getUriInfo().getPathParameters();
        if (parameters.containsKey("companyId")) {
            var company = new CompanyId(TrustedRequestHeaders.canonicalUuid(parameters.getFirst("companyId"), "INVALID_COMPANY_ID"));
            parsed = parsed.forCompany(company);
        }
        context.initialize(parsed);
        MDC.put("processId", parsed.processId().toString());
        MDC.put("userId", parsed.actor());
        if (parsed.companyId() != null) MDC.put("companyId", parsed.companyId().value().toString());
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        var processId = request.getProperty("catalog.processId");
        if (processId != null) response.getHeaders().putSingle("Process-Id", processId);
        MDC.remove("processId");
        MDC.remove("userId");
        MDC.remove("companyId");
    }
}
