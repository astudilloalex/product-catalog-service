package com.alexastudillo.productcatalog.api.search;

import com.alexastudillo.productcatalog.api.Envelope;
import com.alexastudillo.productcatalog.application.RequestContext;
import com.alexastudillo.productcatalog.application.search.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.List;

@Path("/api/v1/catalog-items")
@Produces(MediaType.APPLICATION_JSON)
public class CompanyGroupingResource {
    @Inject SearchUseCases useCases;
    @Inject RequestContext context;
    @Inject ObjectMapper mapper;
    @GET @Path("/group") public Uni<Envelope<GroupPage>> group(@QueryParam("groupBy") String kind,@BeanParam SearchQueryParameters params) {
        return useCases.group(List.of(context.companyId()),params.criteria(mapper),
                SearchQueryParameters.enumeration(GroupKind.class,kind),params.pageRequest())
                .map(page -> Envelope.success(200,"OK",page));
    }
}
