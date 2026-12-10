package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.lifecycle.LifecycleUseCases;
import com.alexastudillo.productcatalog.application.variant.VariantValueKey;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/variants")
@Produces(MediaType.APPLICATION_JSON)
public class VariantLifecycleResource {
    @Inject LifecycleUseCases lifecycle;
    @Inject RequestContext context;
    @POST @Path("/activate/{itemId}/{variantId}") public Uni<Envelope<VariantResponse>> activate(@PathParam("itemId") String item,@PathParam("variantId") String variant) {
        return change(item,variant,CatalogStatus.ACTIVE);
    }
    @POST @Path("/deactivate/{itemId}/{variantId}") public Uni<Envelope<VariantResponse>> deactivate(@PathParam("itemId") String item,@PathParam("variantId") String variant) {
        return change(item,variant,CatalogStatus.INACTIVE);
    }
    @POST @Path("/archive/{itemId}/{variantId}") public Uni<Envelope<VariantResponse>> archive(@PathParam("itemId") String item,@PathParam("variantId") String variant) {
        return change(item,variant,CatalogStatus.ARCHIVED);
    }
    private Uni<Envelope<VariantResponse>> change(String item,String variant,CatalogStatus target) {
        var key=new VariantValueKey(context.companyId(),ApiInputs.uuid(item,"INVALID_ITEM_ID"),ApiInputs.uuid(variant,"INVALID_VARIANT_ID"));
        return lifecycle.variant(key,target).map(value -> Envelope.success(200,"VARIANT_STATUS_CHANGED",VariantResponse.from(value)));
    }
}
