package com.alexastudillo.productcatalog.infrastructure;

import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;
import org.jboss.resteasy.reactive.RestResponse;

@Path("/v1/units")
@Produces(MediaType.APPLICATION_JSON)
@RegisterRestClient(configKey = "measurement")
public interface MeasurementClient {
    record UnitDto(String code, String dimension, Boolean active) {}
    @GET @Path("/{code}")
    Uni<RestResponse<UnitDto>> find(@PathParam("code") String code);
}
