package com.alexastudillo.productcatalog.api.attribute;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.attribute.OptionUseCases;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.UUID;

@Path("/api/v1/attribute-options")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class OptionResource {
    @Inject OptionUseCases useCases;
    @Inject RequestContext context;
    @POST @Path("/create") public Uni<RestResponse<Envelope<OptionResponse>>> create(@Valid @NotNull CreateOptionRequest request) {
        return useCases.create(context.companyId(),attributeId(request.attributeId()),request.toDomain()).map(value ->
                RestResponse.status(RestResponse.Status.CREATED,Envelope.success(201,"ATTRIBUTE_OPTION_CREATED",OptionResponse.from(value))));
    }
    @GET @Path("/get/{attributeId}/{optionId}") public Uni<Envelope<OptionResponse>> get(@PathParam("attributeId") String attribute,@PathParam("optionId") String option) {
        return useCases.find(context.companyId(),attributeId(attribute),optionId(option)).map(value -> Envelope.success(200,"OK",OptionResponse.from(value)));
    }
    @PATCH @Path("/update/{attributeId}/{optionId}") public Uni<Envelope<OptionResponse>> update(@PathParam("attributeId") String attribute,@PathParam("optionId") String option,@NotNull PatchOptionRequest request) {
        return useCases.update(context.companyId(),attributeId(attribute),optionId(option),request.toCommand())
                .map(value -> Envelope.success(200,"ATTRIBUTE_OPTION_UPDATED",OptionResponse.from(value)));
    }
    @POST @Path("/activate/{attributeId}/{optionId}") public Uni<Envelope<OptionResponse>> activate(@PathParam("attributeId") String attribute,@PathParam("optionId") String option) {
        return active(attribute,option,true);
    }
    @POST @Path("/deactivate/{attributeId}/{optionId}") public Uni<Envelope<OptionResponse>> deactivate(@PathParam("attributeId") String attribute,@PathParam("optionId") String option) {
        return active(attribute,option,false);
    }
    @GET @Path("/list") public Uni<Envelope<PageResult<OptionResponse>>> list(@QueryParam("attributeId") String attribute,@BeanParam Parameters params) {
        return useCases.list(context.companyId(),attributeId(attribute),ApiInputs.optionalBoolean(params.active,"INVALID_ACTIVE_FILTER"),params.code,
                ApiInputs.page(params.page,params.limit)).map(page -> Envelope.success(200,"OK",
                new PageResult<>(page.items().stream().map(OptionResponse::from).toList(),page.page(),page.limit(),page.total())));
    }
    private Uni<Envelope<OptionResponse>> active(String attribute,String option,boolean active) {
        return useCases.setActive(context.companyId(),attributeId(attribute),optionId(option),active)
                .map(value -> Envelope.success(200,"ATTRIBUTE_OPTION_STATUS_CHANGED",OptionResponse.from(value)));
    }
    private UUID attributeId(String id) { return ApiInputs.uuid(id,"INVALID_ATTRIBUTE_ID"); }
    private UUID optionId(String id) { return ApiInputs.uuid(id,"INVALID_OPTION_ID"); }
    public static class Parameters {
        @QueryParam("isActive") public String active;
        @QueryParam("code") public String code;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
    }
}
