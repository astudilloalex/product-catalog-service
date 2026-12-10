package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.*;
import com.alexastudillo.productcatalog.domain.attribute.AttributeDataType;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.UUID;

@Path("/api/v1/attribute-definitions")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class AttributeResource {
    @Inject AttributeUseCases useCases;
    @Inject RequestContext context;
    @POST @Path("/create") public Uni<RestResponse<Envelope<AttributeResponse>>> create(@Valid @NotNull CreateAttributeRequest request) {
        return useCases.create(context.companyId(),request.toDomain()).map(value ->
                RestResponse.status(RestResponse.Status.CREATED,Envelope.success(201,"ATTRIBUTE_CREATED",AttributeResponse.from(value))));
    }
    @GET @Path("/get/{attributeId}") public Uni<Envelope<AttributeResponse>> get(@PathParam("attributeId") String id) {
        return useCases.find(context.companyId(),attributeId(id)).map(value -> Envelope.success(200,"OK",AttributeResponse.from(value)));
    }
    @PATCH @Path("/update/{attributeId}") public Uni<Envelope<AttributeResponse>> update(@PathParam("attributeId") String id,@NotNull PatchAttributeRequest request) {
        return useCases.update(context.companyId(),attributeId(id),request.toCommand())
                .map(value -> Envelope.success(200,"ATTRIBUTE_UPDATED",AttributeResponse.from(value)));
    }
    @POST @Path("/activate/{attributeId}") public Uni<Envelope<AttributeResponse>> activate(@PathParam("attributeId") String id) { return active(id,true); }
    @POST @Path("/deactivate/{attributeId}") public Uni<Envelope<AttributeResponse>> deactivate(@PathParam("attributeId") String id) { return active(id,false); }
    @GET @Path("/list") public Uni<Envelope<PageResult<AttributeResponse>>> list(@BeanParam Parameters params) {
        return useCases.list(context.companyId(),params.filters(),ApiInputs.page(params.page,params.limit)).map(page ->
                Envelope.success(200,"OK",new PageResult<>(page.items().stream().map(AttributeResponse::from).toList(),page.page(),page.limit(),page.total())));
    }
    private Uni<Envelope<AttributeResponse>> active(String id,boolean value) {
        return useCases.setActive(context.companyId(),attributeId(id),value)
                .map(attribute -> Envelope.success(200,"ATTRIBUTE_STATUS_CHANGED",AttributeResponse.from(attribute)));
    }
    private UUID attributeId(String id) { return ApiInputs.uuid(id,"INVALID_ATTRIBUTE_ID"); }
    public static class Parameters {
        @QueryParam("code") public String code;
        @QueryParam("name") public String name;
        @QueryParam("dataType") public String type;
        @QueryParam("isActive") public String active;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
        AttributeRepository.Filters filters() {
            try { return new AttributeRepository.Filters(code,name,type==null?null:AttributeDataType.valueOf(type),
                    ApiInputs.optionalBoolean(active,"INVALID_ACTIVE_FILTER")); }
            catch (IllegalArgumentException error) { throw CatalogException.invalid("INVALID_ATTRIBUTE_TYPE"); }
        }
    }
}
