package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.api.Envelope;
import com.alexastudillo.productcatalog.api.HeaderRequestContext;
import com.alexastudillo.productcatalog.api.MultiCompanyQuery;
import com.alexastudillo.productcatalog.application.PageResult;
import com.alexastudillo.productcatalog.application.search.*;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/catalog-items")
@Produces(MediaType.APPLICATION_JSON) @Consumes(MediaType.APPLICATION_JSON)
public class CrossCompanySearchResource {
    @Inject SearchUseCases useCases;
    @Inject HeaderRequestContext context;
    public record GroupingRequest(@Valid SearchFilterRequest filters,
                                  Integer page,Integer limit,@NotNull GroupKind groupBy) {
        SearchRequest query() { return new SearchRequest(filters,page,limit); }
    }
    @MultiCompanyQuery @POST @Path("/search") public Uni<Envelope<PageResult<SearchSummaryResponse>>> search(@Valid @NotNull SearchRequest request) {
        return useCases.search(context.queryCompanies(),request.criteria(),request.pageRequest())
                .map(page -> Envelope.success(200,"OK",SearchSummaryResponse.page(page)));
    }
    @MultiCompanyQuery @POST @Path("/group") public Uni<Envelope<GroupPage>> group(@Valid @NotNull GroupingRequest request) {
        var query=request.query();
        return useCases.group(context.queryCompanies(),query.criteria(),request.groupBy(),query.pageRequest())
                .map(page -> Envelope.success(200,"OK",page));
    }
}
