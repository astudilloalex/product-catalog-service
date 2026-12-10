package com.alexastudillo.productcatalog.api;

import com.alexastudillo.productcatalog.application.CatalogException;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.*;
import jakarta.ws.rs.core.Context;
import java.util.Locale;
import java.util.Set;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logmanager.MDC;

@Provider
@Priority(Priorities.AUTHORIZATION)
public class RequestContextFilter implements ContainerRequestFilter, ContainerResponseFilter {
    @Inject HeaderRequestContext context;
    @Context ResourceInfo resourceInfo;
    private static final Set<String> COMPANY_QUERY_KEYS = Set.of(
            "companyid", "companyids", "company-id", "authorized-company-ids", "authorizedcompanyids");

    @Override
    public void filter(ContainerRequestContext request) {
        var path = request.getUriInfo().getPath();
        if (!path.startsWith("api/v1/") && !path.startsWith("/api/v1/")) return;
        var headers = request.getHeaders();
        var process = headers.get("Process-Id");
        if (process != null && process.size() == 1) {
            var processId = TrustedRequestHeaders.canonicalUuid(process.getFirst(), "INVALID_PROCESS_ID");
            request.setProperty("catalog.processId", processId.toString());
        }
        var parsed = TrustedRequestHeaders.parse(headers.get("Company-Id"), headers.get("Authorized-Company-Ids"),
                headers.get("User-Id"), headers.get("Process-Id"));
        request.setProperty("catalog.processId", parsed.processId().toString());
        rejectCompanyQueryParameters(request);
        var method = resourceInfo.getResourceMethod();
        if (method == null || !method.isAnnotationPresent(MultiCompanyQuery.class)) {
            parsed.requireSelection();
        }
        context.initialize(parsed);
        MDC.put("processId", parsed.processId().toString());
        MDC.put("userId", parsed.actor());
        if (parsed.companyId() != null) MDC.put("companyId", parsed.companyId().value().toString());
    }

    private void rejectCompanyQueryParameters(ContainerRequestContext request) {
        if (request.getUriInfo().getQueryParameters().keySet().stream()
                .map(name -> name.toLowerCase(Locale.ROOT)).anyMatch(COMPANY_QUERY_KEYS::contains)) {
            throw CatalogException.invalid("INVALID_COMPANY_SCOPE");
        }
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
