package com.alexastudillo.productcatalog.api.barcode;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.barcode.*;
import com.alexastudillo.productcatalog.application.variant.VariantValueKey;
import com.alexastudillo.productcatalog.domain.barcode.BarcodeType;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.UUID;

@Path("/v1/companies/{companyId}/catalog-items/{itemId}/variants/{variantId}/barcodes")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class BarcodeResource {
    @Inject BarcodeUseCases useCases;
    @Inject RequestContext context;
    @POST public Uni<RestResponse<Envelope<BarcodeResponse>>> create(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                                                                    @Valid @NotNull CreateBarcodeRequest request) {
        var key=key(item,variant);
        return useCases.create(key,request.toDomain()).map(value -> RestResponse.status(RestResponse.Status.CREATED,
                Envelope.success(201,"BARCODE_CREATED",BarcodeResponse.from(key.itemId(),value))));
    }
    @GET @Path("/{barcodeId}") public Uni<Envelope<BarcodeResponse>> get(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                                                                       @PathParam("barcodeId") String barcode) {
        var key=key(item,variant);
        return useCases.find(key,id(barcode)).map(value -> Envelope.success(200,"OK",BarcodeResponse.from(key.itemId(),value)));
    }
    @PATCH @Path("/{barcodeId}") public Uni<Envelope<BarcodeResponse>> patch(@PathParam("itemId") String item,@PathParam("variantId") String variant,
                                                   @PathParam("barcodeId") String barcode,@NotNull PatchBarcodeRequest request) {
        return active(key(item,variant),barcode,request.desired());
    }
    @POST @Path("/{barcodeId}/activate") public Uni<Envelope<BarcodeResponse>> activate(@PathParam("itemId") String item,
                @PathParam("variantId") String variant,@PathParam("barcodeId") String barcode) { return active(key(item,variant),barcode,true); }
    @POST @Path("/{barcodeId}/deactivate") public Uni<Envelope<BarcodeResponse>> deactivate(@PathParam("itemId") String item,
                @PathParam("variantId") String variant,@PathParam("barcodeId") String barcode) { return active(key(item,variant),barcode,false); }
    @GET public Uni<Envelope<PageResult<BarcodeResponse>>> list(@PathParam("itemId") String item,@PathParam("variantId") String variant,@BeanParam Parameters params) {
        var key=key(item,variant);
        return useCases.list(key,params.filters(),ApiInputs.page(params.page,params.limit)).map(page -> Envelope.success(200,"OK",
                new PageResult<>(page.items().stream().map(value -> BarcodeResponse.from(key.itemId(),value)).toList(),page.page(),page.limit(),page.total())));
    }
    private Uni<Envelope<BarcodeResponse>> active(VariantValueKey key,String barcode,Boolean desired) {
        return useCases.setActive(key,id(barcode),desired).map(value ->
                Envelope.success(200,"BARCODE_STATUS_CHANGED",BarcodeResponse.from(key.itemId(),value)));
    }
    private VariantValueKey key(String item,String variant) {
        return new VariantValueKey(context.companyId(),ApiInputs.uuid(item,"INVALID_ITEM_ID"),ApiInputs.uuid(variant,"INVALID_VARIANT_ID"));
    }
    private UUID id(String value) { return ApiInputs.uuid(value,"INVALID_BARCODE_ID"); }
    public static BarcodeType type(String raw) {
        if(raw==null) return null;
        try { return BarcodeType.valueOf(raw); }
        catch(IllegalArgumentException error) { throw CatalogException.invalid("INVALID_BARCODE_TYPE"); }
    }
    public static class Parameters {
        @QueryParam("barcodeType") public String type;
        @QueryParam("isActive") public String active;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
        BarcodeRepository.Filters filters() { return new BarcodeRepository.Filters(BarcodeResource.type(type),ApiInputs.optionalBoolean(active,"INVALID_ACTIVE_FILTER")); }
    }
}
