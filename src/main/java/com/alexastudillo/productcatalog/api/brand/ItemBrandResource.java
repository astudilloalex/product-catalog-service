package com.alexastudillo.productcatalog.api.brand;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.brand.ItemBrandUseCases;
import com.alexastudillo.productcatalog.domain.brand.ItemBrandLink;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.*;

@Path("/api/v1/item-brands")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class ItemBrandResource {
    @Inject ItemBrandUseCases useCases;
    @Inject RequestContext context;
    public record ReplaceBrands(@NotNull @Size(max=1000) List<@NotNull String> brandIds) {}
    public record LinkResponse(UUID brandId,java.time.Instant createdAt,String createdBy) {
        static LinkResponse from(ItemBrandLink link) { return new LinkResponse(link.brandId(),link.createdAt(),link.createdBy()); }
    }
    @GET @Path("/list") public Uni<Envelope<List<LinkResponse>>> list(@QueryParam("itemId") String itemId) {
        return useCases.list(context.companyId(),item(itemId)).map(this::response);
    }
    @PUT @Path("/replace/{itemId}") public Uni<Envelope<List<LinkResponse>>> replace(@PathParam("itemId") String itemId,@Valid @NotNull ReplaceBrands request) {
        var ids=request.brandIds().stream().map(this::brand).toList();
        return useCases.replace(context.companyId(),item(itemId),ids).map(this::response);
    }
    @PUT @Path("/add/{itemId}/{brandId}") public Uni<Envelope<List<LinkResponse>>> add(@PathParam("itemId") String itemId,@PathParam("brandId") String brandId) {
        return useCases.add(context.companyId(),item(itemId),brand(brandId)).map(this::response);
    }
    @DELETE @Path("/remove/{itemId}/{brandId}") public Uni<Envelope<List<LinkResponse>>> remove(@PathParam("itemId") String itemId,@PathParam("brandId") String brandId) {
        return useCases.remove(context.companyId(),item(itemId),brand(brandId)).map(this::response);
    }
    private UUID item(String id) { return ApiInputs.uuid(id,"INVALID_ITEM_ID"); }
    private UUID brand(String id) { return ApiInputs.uuid(id,"INVALID_BRAND_ID"); }
    private Envelope<List<LinkResponse>> response(List<ItemBrandLink> links) {
        return Envelope.success(200,"OK",links.stream().map(LinkResponse::from).toList());
    }
}
