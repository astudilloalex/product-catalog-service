package com.alexastudillo.productcatalog.api.configuration;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.configuration.ConfigurationUseCases;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.*;

@Path("/api/v1/item-attribute-configurations")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class ConfigurationResource {
    @Inject ConfigurationUseCases useCases;
    @Inject RequestContext context;
    @GET @Path("/list") public Uni<Envelope<List<ConfigurationResponse>>> list(@QueryParam("itemId") String item) {
        return useCases.list(context.companyId(),item(item)).map(values -> Envelope.success(200,"OK",values.stream().map(ConfigurationResponse::from).toList()));
    }
    @PUT @Path("/set/{itemId}/{attributeId}") public Uni<Envelope<ConfigurationResponse>> put(@PathParam("itemId") String item,@PathParam("attributeId") String attribute,
                                                                               @Valid @NotNull PutConfigurationRequest request) {
        return useCases.put(context.companyId(),item(item),attribute(attribute),request.toDomain())
                .map(value -> Envelope.success(200,"CONFIGURATION_SAVED",ConfigurationResponse.from(value)));
    }
    @PATCH @Path("/update/{itemId}/{attributeId}") public Uni<Envelope<ConfigurationResponse>> patch(@PathParam("itemId") String item,@PathParam("attributeId") String attribute,
                                                                                   @NotNull PatchConfigurationRequest request) {
        return useCases.patch(context.companyId(),item(item),attribute(attribute),request.toCommand())
                .map(value -> Envelope.success(200,"CONFIGURATION_SAVED",ConfigurationResponse.from(value)));
    }
    @DELETE @Path("/remove/{itemId}/{attributeId}") public Uni<Envelope<Void>> delete(@PathParam("itemId") String item,@PathParam("attributeId") String attribute) {
        return useCases.delete(context.companyId(),item(item),attribute(attribute))
                .replaceWith(Envelope.success(200,"CONFIGURATION_REMOVED",null));
    }
    private UUID item(String value) { return ApiInputs.uuid(value,"INVALID_ITEM_ID"); }
    private UUID attribute(String value) { return ApiInputs.uuid(value,"INVALID_ATTRIBUTE_ID"); }
}
