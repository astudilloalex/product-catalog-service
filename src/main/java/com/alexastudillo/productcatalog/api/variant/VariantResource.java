package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.variant.*;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.UUID;

@Path("/v1/companies/{companyId}/catalog-items/{itemId}/variants")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class VariantResource {
    @Inject VariantUseCases useCases;
    @Inject RequestContext context;
    @Inject com.alexastudillo.productcatalog.application.media.MediaUseCases media;
    @POST public Uni<RestResponse<Envelope<VariantResponse>>> create(@PathParam("itemId") String item,@Valid @NotNull CreateVariantRequest request) {
        return useCases.create(context.companyId(),item(item),request.toCommand()).map(value ->
                RestResponse.status(RestResponse.Status.CREATED,Envelope.success(201,"VARIANT_CREATED",VariantResponse.from(value))));
    }
    @GET @Path("/{variantId}") public Uni<Envelope<VariantResponse>> get(@PathParam("itemId") String item,@PathParam("variantId") String variant) {
        return useCases.find(context.companyId(),item(item),variant(variant)).chain(value -> media.preview(value.variant().company(),
                value.variant().itemId(),value.variant().id()).map(values -> Envelope.success(200,"OK",VariantResponse.from(value,
                        values.stream().map(com.alexastudillo.productcatalog.api.media.MediaPreviewResponse::from).toList()))));
    }
    @PATCH @Path("/{variantId}") public Uni<Envelope<VariantResponse>> patch(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                                                                            @NotNull PatchVariantRequest request) {
        return useCases.patch(context.companyId(),item(item),variant(variant),request.toCommand())
                .map(value -> Envelope.success(200,"VARIANT_UPDATED",VariantResponse.from(value)));
    }
    @GET public Uni<Envelope<PageResult<VariantResponse>>> list(@PathParam("itemId") String item,@BeanParam Parameters parameters) {
        return useCases.list(context.companyId(),item(item),parameters.filters(),ApiInputs.page(parameters.page,parameters.limit)).map(page ->
                Envelope.success(200,"OK",new PageResult<>(page.items().stream().map(VariantResponse::from).toList(),page.page(),page.limit(),page.total())));
    }
    private UUID item(String id) { return ApiInputs.uuid(id,"INVALID_ITEM_ID"); }
    private UUID variant(String id) { return ApiInputs.uuid(id,"INVALID_VARIANT_ID"); }
    public static class Parameters {
        @QueryParam("sku") public String sku;
        @QueryParam("status") public String status;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
        VariantRepository.Filters filters() {
            try { return new VariantRepository.Filters(sku,status==null?null:CatalogStatus.valueOf(status)); }
            catch (IllegalArgumentException error) { throw CatalogException.invalid("INVALID_VARIANT_STATUS"); }
        }
    }
}
