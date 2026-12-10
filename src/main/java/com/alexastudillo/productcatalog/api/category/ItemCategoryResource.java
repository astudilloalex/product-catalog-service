package com.alexastudillo.productcatalog.api.category;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.category.ItemCategoryUseCases;
import com.alexastudillo.productcatalog.domain.category.ItemCategoryLink;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.*;

@Path("/api/v1/item-categories")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class ItemCategoryResource {
    @Inject ItemCategoryUseCases useCases;
    @Inject RequestContext context;
    public record ReplaceCategories(@NotNull @Size(max=1000) List<@NotNull String> categoryIds) {}
    public record LinkResponse(UUID categoryId,java.time.Instant createdAt,String createdBy) {
        static LinkResponse from(ItemCategoryLink link) { return new LinkResponse(link.categoryId(),link.createdAt(),link.createdBy()); }
    }
    @GET @Path("/list") public Uni<Envelope<List<LinkResponse>>> list(@QueryParam("itemId") String itemId) {
        return useCases.list(context.companyId(),item(itemId)).map(this::response);
    }
    @PUT @Path("/replace/{itemId}") public Uni<Envelope<List<LinkResponse>>> replace(@PathParam("itemId") String itemId,@Valid @NotNull ReplaceCategories request) {
        var ids=request.categoryIds().stream().map(this::category).toList();
        return useCases.replace(context.companyId(),item(itemId),ids).map(this::response);
    }
    @PUT @Path("/add/{itemId}/{categoryId}") public Uni<Envelope<List<LinkResponse>>> add(@PathParam("itemId") String itemId,@PathParam("categoryId") String categoryId) {
        return useCases.add(context.companyId(),item(itemId),category(categoryId)).map(this::response);
    }
    @DELETE @Path("/remove/{itemId}/{categoryId}") public Uni<Envelope<List<LinkResponse>>> remove(@PathParam("itemId") String itemId,@PathParam("categoryId") String categoryId) {
        return useCases.remove(context.companyId(),item(itemId),category(categoryId)).map(this::response);
    }
    private UUID item(String id) { return ApiInputs.uuid(id,"INVALID_ITEM_ID"); }
    private UUID category(String id) { return ApiInputs.uuid(id,"INVALID_CATEGORY_ID"); }
    private Envelope<List<LinkResponse>> response(List<ItemCategoryLink> links) {
        return Envelope.success(200,"OK",links.stream().map(LinkResponse::from).toList());
    }
}
