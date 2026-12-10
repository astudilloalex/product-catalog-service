package com.alexastudillo.productcatalog.api.brand;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.brand.*;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.UUID;

@Path("/api/v1/brands")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class BrandResource {
    @Inject BrandUseCases useCases;
    @Inject RequestContext context;
    @POST @Path("/create") public Uni<RestResponse<Envelope<BrandResponse>>> create(@Valid @NotNull CreateBrandRequest request) {
        return useCases.create(context.companyId(),request.toDomain()).map(brand ->
                RestResponse.status(RestResponse.Status.CREATED,Envelope.success(201,"BRAND_CREATED",BrandResponse.from(brand))));
    }
    @GET @Path("/get/{brandId}") public Uni<Envelope<BrandResponse>> get(@PathParam("brandId") String id) {
        return useCases.find(context.companyId(),brandId(id)).map(value -> Envelope.success(200,"OK",BrandResponse.from(value)));
    }
    @PATCH @Path("/update/{brandId}") public Uni<Envelope<BrandResponse>> update(@PathParam("brandId") String id,@NotNull PatchBrandRequest request) {
        return useCases.update(context.companyId(),brandId(id),request.toCommand())
                .map(value -> Envelope.success(200,"BRAND_UPDATED",BrandResponse.from(value)));
    }
    @POST @Path("/activate/{brandId}") public Uni<Envelope<BrandResponse>> activate(@PathParam("brandId") String id) {
        return active(id,true);
    }
    @POST @Path("/deactivate/{brandId}") public Uni<Envelope<BrandResponse>> deactivate(@PathParam("brandId") String id) {
        return active(id,false);
    }
    @GET @Path("/list") public Uni<Envelope<PageResult<BrandResponse>>> list(@BeanParam Parameters params) {
        return useCases.list(context.companyId(),params.filters(),ApiInputs.page(params.page,params.limit)).map(page ->
                Envelope.success(200,"OK",new PageResult<>(page.items().stream().map(BrandResponse::from).toList(),page.page(),page.limit(),page.total())));
    }
    private Uni<Envelope<BrandResponse>> active(String id,boolean value) {
        return useCases.setActive(context.companyId(),brandId(id),value)
                .map(brand -> Envelope.success(200,"BRAND_STATUS_CHANGED",BrandResponse.from(brand)));
    }
    private UUID brandId(String id) { return ApiInputs.uuid(id,"INVALID_BRAND_ID"); }
    public static class Parameters {
        @QueryParam("code") public String code;
        @QueryParam("name") public String name;
        @QueryParam("isActive") public String active;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
        BrandRepository.Filters filters() { return new BrandRepository.Filters(code,name,ApiInputs.optionalBoolean(active,"INVALID_ACTIVE_FILTER")); }
    }
}
