package com.alexastudillo.productcatalog.api.media;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.media.MediaUseCases;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.*;

@Path("/api/v1/item-media")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class MediaResource {
    @Inject MediaUseCases useCases;
    @Inject RequestContext context;
    public record ReorderRequest(@NotNull @Size(max=1000) List<@NotNull String> mediaIds) {}
    @POST @Path("/create") public Uni<RestResponse<Envelope<MediaResponse>>> create(@Valid @NotNull CreateMediaRequest request) {
        return useCases.create(context.companyId(),item(request.itemId()),ApiInputs.optionalUuid(request.variantId(),"INVALID_VARIANT_ID"),request.toDomain())
                .map(value -> RestResponse.status(RestResponse.Status.CREATED,Envelope.success(201,"MEDIA_CREATED",MediaResponse.from(value))));
    }
    @GET @Path("/get/{itemId}/{mediaId}") public Uni<Envelope<MediaResponse>> get(@PathParam("itemId") String item,@PathParam("mediaId") String media) {
        return useCases.find(context.companyId(),item(item),id(media)).map(value -> Envelope.success(200,"OK",MediaResponse.from(value)));
    }
    @PATCH @Path("/update/{itemId}/{mediaId}") public Uni<Envelope<MediaResponse>> patch(@PathParam("itemId") String item,@PathParam("mediaId") String media,
                                                                        @NotNull PatchMediaRequest request) {
        return useCases.patch(context.companyId(),item(item),id(media),request.toCommand()).map(value -> Envelope.success(200,"MEDIA_UPDATED",MediaResponse.from(value)));
    }
    @DELETE @Path("/delete/{itemId}/{mediaId}") public Uni<Envelope<Void>> delete(@PathParam("itemId") String item,@PathParam("mediaId") String media) {
        return useCases.delete(context.companyId(),item(item),id(media)).replaceWith(Envelope.success(200,"MEDIA_REMOVED",null));
    }
    @PUT @Path("/reorder/{itemId}") public Uni<Envelope<List<MediaResponse>>> reorder(@PathParam("itemId") String item,@Valid @NotNull ReorderRequest request) {
        return useCases.reorder(context.companyId(),item(item),request.mediaIds().stream().map(this::id).toList())
                .map(values -> Envelope.success(200,"MEDIA_REORDERED",values.stream().map(MediaResponse::from).toList()));
    }
    @GET @Path("/list") public Uni<Envelope<PageResult<MediaResponse>>> list(@QueryParam("itemId") String item,@BeanParam Parameters params) {
        return useCases.list(context.companyId(),item(item),ApiInputs.optionalUuid(params.variant,"INVALID_VARIANT_ID"),ApiInputs.page(params.page,params.limit))
                .map(page -> Envelope.success(200,"OK",new PageResult<>(page.items().stream().map(MediaResponse::from).toList(),page.page(),page.limit(),page.total())));
    }
    private UUID item(String value) { return ApiInputs.uuid(value,"INVALID_ITEM_ID"); }
    private UUID id(String value) { return ApiInputs.uuid(value,"INVALID_MEDIA_ID"); }
    public static class Parameters {
        @QueryParam("variantId") public String variant;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
    }
}
