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

@Path("/v1/companies/{companyId}/catalog-items")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CatalogItemResource {
    @Inject CatalogItemUseCases useCases;
    @Inject RequestContext context;
    @Inject com.alexastudillo.productcatalog.application.media.MediaUseCases media;

    @POST
    public Uni<RestResponse<Envelope<ItemResponse>>> create(@Valid @NotNull CreateItemRequest request) {
        return useCases.create(context.companyId(), request.toDomain()).map(item ->
                RestResponse.status(RestResponse.Status.CREATED, Envelope.success(201, "ITEM_CREATED", ItemResponse.from(item))));
    }

    @GET @Path("/{itemId}")
    public Uni<Envelope<ItemResponse>> find(@PathParam("itemId") String itemId) {
        return useCases.find(context.companyId(),parseId(itemId)).chain(item -> media.preview(item.company(),item.id(),null)
                .map(values -> Envelope.success(200,"OK",ItemResponse.from(item,values.stream()
                        .map(com.alexastudillo.productcatalog.api.media.MediaPreviewResponse::from).toList()))));
    }

    @PATCH @Path("/{itemId}")
    public Uni<Envelope<ItemResponse>> update(@PathParam("itemId") String itemId, @NotNull PatchItemRequest request) {
        return useCases.update(context.companyId(), parseId(itemId), request.toCommand())
                .map(item -> Envelope.success(200, "ITEM_UPDATED", ItemResponse.from(item)));
    }

    @GET
    public Uni<Envelope<PageResult<ItemResponse>>> list(@BeanParam ListParameters params) {
        return useCases.list(context.companyId(), params.filters(), params.pageRequest()).map(page ->
                Envelope.success(200, "OK", new PageResult<>(page.items().stream().map(ItemResponse::from).toList(),
                        page.page(), page.limit(), page.total())));
    }

    private UUID parseId(String value) {
        try {
            var id = UUID.fromString(value);
            if (id.toString().equals(value)) return id;
        } catch (IllegalArgumentException ignored) { }
        throw CatalogException.invalid("INVALID_ITEM_ID");
    }

    public static class ListParameters {
        @QueryParam("code") public String code;
        @QueryParam("name") public String name;
        @QueryParam("itemType") public String itemType;
        @QueryParam("status") public String status;
        @QueryParam("brandId") public String brandId;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
        ItemFilters filters() {
            try {
                return new ItemFilters(code, name, itemType == null ? null : ItemType.valueOf(itemType),
                        status == null ? null : CatalogStatus.valueOf(status),
                        com.alexastudillo.productcatalog.api.ApiInputs.optionalUuid(brandId,"INVALID_BRAND_ID"));
            } catch (IllegalArgumentException error) {
                throw CatalogException.invalid("INVALID_ITEM_FILTER");
            }
        }
        PageRequest pageRequest() {
            try { return new PageRequest(Integer.parseInt(page), Integer.parseInt(limit)); }
            catch (NumberFormatException error) { throw CatalogException.invalid("INVALID_PAGINATION"); }
        }
    }
}
