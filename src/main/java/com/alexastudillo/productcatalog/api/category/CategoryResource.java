package com.alexastudillo.productcatalog.api.category;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.category.*;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestResponse;
import java.util.*;

@Path("/api/v1/categories")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class CategoryResource {
    @Inject CategoryUseCases useCases;
    @Inject RequestContext context;
    @POST @Path("/create") public Uni<RestResponse<Envelope<CategoryResponse>>> create(@Valid @NotNull CreateCategoryRequest request) {
        return useCases.create(context.companyId(),request.toDomain()).map(category ->
                RestResponse.status(RestResponse.Status.CREATED,Envelope.success(201,"CATEGORY_CREATED",CategoryResponse.from(category))));
    }
    @GET @Path("/get/{categoryId}") public Uni<Envelope<CategoryResponse>> get(@PathParam("categoryId") String id) {
        return useCases.find(context.companyId(),categoryId(id)).map(value -> Envelope.success(200,"OK",CategoryResponse.from(value)));
    }
    @PATCH @Path("/update/{categoryId}") public Uni<Envelope<CategoryResponse>> update(@PathParam("categoryId") String id,@NotNull PatchCategoryRequest request) {
        return useCases.update(context.companyId(),categoryId(id),request.toCommand())
                .map(value -> Envelope.success(200,"CATEGORY_UPDATED",CategoryResponse.from(value)));
    }
    @POST @Path("/activate/{categoryId}") public Uni<Envelope<CategoryResponse>> activate(@PathParam("categoryId") String id) {
        return active(id,true);
    }
    @POST @Path("/deactivate/{categoryId}") public Uni<Envelope<CategoryResponse>> deactivate(@PathParam("categoryId") String id) {
        return active(id,false);
    }
    @GET @Path("/get-tree/{categoryId}") public Uni<Envelope<List<CategoryTreeNode>>> tree(@PathParam("categoryId") String id) {
        return useCases.tree(context.companyId(),categoryId(id)).map(value -> Envelope.success(200,"OK",value));
    }
    @GET @Path("/list") public Uni<Envelope<PageResult<CategoryResponse>>> list(@BeanParam Parameters params) {
        return useCases.list(context.companyId(),params.filters(),ApiInputs.page(params.page,params.limit)).map(page ->
                Envelope.success(200,"OK",new PageResult<>(page.items().stream().map(CategoryResponse::from).toList(),page.page(),page.limit(),page.total())));
    }
    private Uni<Envelope<CategoryResponse>> active(String id,boolean value) {
        return useCases.setActive(context.companyId(),categoryId(id),value)
                .map(category -> Envelope.success(200,"CATEGORY_STATUS_CHANGED",CategoryResponse.from(category)));
    }
    private UUID categoryId(String id) { return ApiInputs.uuid(id,"INVALID_CATEGORY_ID"); }

    public static class Parameters {
        @QueryParam("parentId") public String parentId;
        @QueryParam("code") public String code;
        @QueryParam("rootsOnly") @DefaultValue("false") public String rootsOnly;
        @QueryParam("isActive") public String active;
        @QueryParam("page") @DefaultValue("0") public String page;
        @QueryParam("limit") @DefaultValue("20") public String limit;
        CategoryRepository.Filters filters() {
            var roots=ApiInputs.optionalBoolean(rootsOnly,"INVALID_ROOT_FILTER");
            if (Boolean.TRUE.equals(roots) && parentId!=null) throw CatalogException.invalid("INVALID_PARENT_FILTER");
            return new CategoryRepository.Filters(ApiInputs.optionalUuid(parentId,"INVALID_PARENT_ID"),Boolean.TRUE.equals(roots),
                    ApiInputs.optionalBoolean(active,"INVALID_ACTIVE_FILTER"),code);
        }
    }
}
