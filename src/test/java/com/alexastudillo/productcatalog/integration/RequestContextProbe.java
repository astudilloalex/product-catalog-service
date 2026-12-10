package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.api.Envelope;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

/** Test-only route exercising CDI and reactive request metadata end to end. */
@Path("/v1/companies/{companyId}/test-context")
@Produces(MediaType.APPLICATION_JSON)
public class RequestContextProbe {
    @Inject RequestContext context;

    @org.eclipse.microprofile.openapi.annotations.Operation(hidden = true)
    @GET
    public Uni<Envelope<String>> company() {
        return Uni.createFrom().item(() -> Envelope.success(200, "OK", context.companyId().value().toString()));
    }

    @org.eclipse.microprofile.openapi.annotations.Operation(hidden = true)
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Envelope<String> validate(@jakarta.validation.Valid Input input) {
        return Envelope.success(200, "OK", input.name());
    }

    public record Input(@jakarta.validation.constraints.NotBlank String name) {}
}
