package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.Envelope;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.variant.VariantUseCases;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/v1/companies/{companyId}/variants")
@Produces(MediaType.APPLICATION_JSON)
public class VariantLookupResource {
    @Inject VariantUseCases useCases;
    @Inject RequestContext context;
    @GET public Uni<Envelope<VariantResponse>> findBySku(@QueryParam("sku") String sku) {
        return useCases.findBySku(context.companyId(),sku).map(value -> Envelope.success(200,"OK",VariantResponse.from(value)));
    }
}
