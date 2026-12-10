package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.api.value.*;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.variant.*;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.*;

@Path("/api/v1/variant-attribute-values")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class VariantValueResource {
    @Inject VariantValueUseCases useCases;
    @Inject RequestContext context;
    @GET @Path("/list") public Uni<Envelope<List<AttributeValueResponse>>> list(@QueryParam("itemId") String item,@QueryParam("variantId") String variant) {
        return useCases.list(key(item,variant)).map(values -> Envelope.success(200,"OK",values.stream().map(AttributeValueResponse::from).toList()));
    }
    @PUT @Path("/batch-update/{itemId}/{variantId}") public Uni<Envelope<List<AttributeValueResponse>>> batch(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                                                                   @Valid @NotNull VariantValueBatchRequest request) {
        return useCases.batch(key(item,variant),request.toCommand()).map(values ->
                Envelope.success(200,"ATTRIBUTE_VALUES_SAVED",values.stream().map(AttributeValueResponse::from).toList()));
    }
    @PUT @Path("/set/{itemId}/{variantId}/{attributeId}") public Uni<Envelope<AttributeValueResponse>> set(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                @PathParam("attributeId") String attribute,@Valid @NotNull AttributeValueInput input) {
        return useCases.set(key(item,variant),attribute(attribute),input.toDomain())
                .map(value -> Envelope.success(200,"ATTRIBUTE_VALUE_SAVED",AttributeValueResponse.from(value)));
    }
    @DELETE @Path("/clear/{itemId}/{variantId}/{attributeId}") public Uni<Envelope<AttributeValueResponse>> clear(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                @PathParam("attributeId") String attribute) {
        return useCases.set(key(item,variant),attribute(attribute),null)
                .map(value -> Envelope.success(200,"ATTRIBUTE_VALUE_CLEARED",AttributeValueResponse.from(value)));
    }
    private VariantValueKey key(String item,String variant) {
        return new VariantValueKey(context.companyId(),ApiInputs.uuid(item,"INVALID_ITEM_ID"),ApiInputs.uuid(variant,"INVALID_VARIANT_ID"));
    }
    private UUID attribute(String value) { return ApiInputs.uuid(value,"INVALID_ATTRIBUTE_ID"); }
}
