package com.alexastudillo.productcatalog.api.item;

import com.alexastudillo.productcatalog.api.Envelope;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.item.*;
import com.alexastudillo.productcatalog.domain.CatalogStatus;
import com.alexastudillo.productcatalog.domain.item.ItemType;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.UUID;

@Path("/api/v1/catalog-items")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CatalogItemResource {
    @Inject CatalogItemUseCases useCases;
    @Inject RequestContext context;
    @Inject com.alexastudillo.productcatalog.application.search.SearchUseCases search;
    @Inject com.fasterxml.jackson.databind.ObjectMapper mapper;
    @Inject com.alexastudillo.productcatalog.application.media.MediaUseCases media;

    @POST @Path("/create")
    public Uni<RestResponse<Envelope<ItemResponse>>> create(@Valid @NotNull CreateItemRequest request) {
        return useCases.create(context.companyId(), request.toDomain()).map(item ->
                RestResponse.status(RestResponse.Status.CREATED, Envelope.success(201, "ITEM_CREATED", ItemResponse.from(item))));
    }

    @GET @Path("/get/{itemId}")
    public Uni<Envelope<ItemResponse>> find(@PathParam("itemId") String itemId) {
        return useCases.find(context.companyId(),parseId(itemId)).chain(item -> media.preview(item.company(),item.id(),null)
                .map(values -> Envelope.success(200,"OK",ItemResponse.from(item,values.stream()
                        .map(com.alexastudillo.productcatalog.api.media.MediaPreviewResponse::from).toList()))));
    }

    @PATCH @Path("/update/{itemId}")
    public Uni<Envelope<ItemResponse>> update(@PathParam("itemId") String itemId, @NotNull PatchItemRequest request) {
        return useCases.update(context.companyId(), parseId(itemId), request.toCommand())
                .map(item -> Envelope.success(200, "ITEM_UPDATED", ItemResponse.from(item)));
    }

    @GET @Path("/list")
    public Uni<Envelope<PageResult<com.alexastudillo.productcatalog.api.search.SearchSummaryResponse>>> list(
            @BeanParam com.alexastudillo.productcatalog.api.search.SearchQueryParameters params) {
        return search.search(java.util.List.of(context.companyId()),params.criteria(mapper),params.pageRequest())
                .map(page -> Envelope.success(200,"OK",com.alexastudillo.productcatalog.api.search.SearchSummaryResponse.page(page)));
    }

    private UUID parseId(String value) {
        try {
            var id = UUID.fromString(value);
            if (id.toString().equals(value)) return id;
        } catch (IllegalArgumentException ignored) { }
        throw CatalogException.invalid("INVALID_ITEM_ID");
    }

}
