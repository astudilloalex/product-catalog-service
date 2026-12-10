package com.alexastudillo.productcatalog.api.item;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.lifecycle.LifecycleUseCases;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/v1/companies/{companyId}/catalog-items/{itemId}")
@Produces(MediaType.APPLICATION_JSON)
public class ItemLifecycleResource {
    @Inject LifecycleUseCases lifecycle;
    @Inject RequestContext context;
    @POST @Path("/activate") public Uni<Envelope<ItemResponse>> activate(@PathParam("itemId") String id) { return change(id,CatalogStatus.ACTIVE); }
    @POST @Path("/deactivate") public Uni<Envelope<ItemResponse>> deactivate(@PathParam("itemId") String id) { return change(id,CatalogStatus.INACTIVE); }
    @POST @Path("/archive") public Uni<Envelope<ItemResponse>> archive(@PathParam("itemId") String id) { return change(id,CatalogStatus.ARCHIVED); }
    private Uni<Envelope<ItemResponse>> change(String id,CatalogStatus target) {
        return lifecycle.item(context.companyId(),ApiInputs.uuid(id,"INVALID_ITEM_ID"),target)
                .map(value -> Envelope.success(200,"ITEM_STATUS_CHANGED",ItemResponse.from(value)));
    }
}
