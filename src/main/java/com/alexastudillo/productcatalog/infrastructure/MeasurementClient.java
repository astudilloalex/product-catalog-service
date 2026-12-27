package com.alexastudillo.productcatalog.infrastructure;

import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@Path("/api/v1/measurement-units")
@Produces(MediaType.APPLICATION_JSON)
@RegisterRestClient(configKey = "measurement")
public interface MeasurementClient {
    @GET @Path("/resolve")
    Uni<Response> resolve(@QueryParam("system") String system,
                          @QueryParam("code") String code,
                          @HeaderParam("Process-Id") String processId,
                          @HeaderParam("User-Id") String actor);
}
