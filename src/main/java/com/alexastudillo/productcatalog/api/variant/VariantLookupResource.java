package com.alexastudillo.productcatalog.api.variant;

import com.alexastudillo.productcatalog.api.*;
import com.alexastudillo.productcatalog.api.barcode.BarcodeResource;
import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.barcode.BarcodeUseCases;
import com.alexastudillo.productcatalog.application.variant.VariantUseCases;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/v1/companies/{companyId}/variants")
@Produces(MediaType.APPLICATION_JSON)
public class VariantLookupResource {
    @Inject VariantUseCases useCases;
    @Inject BarcodeUseCases barcodes;
    @Inject RequestContext context;
    @GET public Uni<Envelope<VariantResponse>> lookup(@BeanParam LookupParameters params) {
        if((params.sku==null)==(params.barcode==null)) throw CatalogException.invalid("INVALID_VARIANT_LOOKUP");
        if(params.sku!=null && (params.barcodeType!=null || params.includeInactive!=null)) {
            throw CatalogException.invalid("INVALID_VARIANT_LOOKUP");
        }
        var result=params.sku!=null?useCases.findBySku(context.companyId(),params.sku):
                barcodes.lookup(context.companyId(),params.barcode,BarcodeResource.type(params.barcodeType),
                        Boolean.TRUE.equals(ApiInputs.optionalBoolean(params.includeInactive,"INVALID_ACTIVE_FILTER")));
        return result.map(value -> Envelope.success(200,"OK",VariantResponse.from(value)));
    }
    public static class LookupParameters {
        @QueryParam("sku") public String sku;
        @QueryParam("barcode") public String barcode;
        @QueryParam("barcodeType") public String barcodeType;
        @QueryParam("includeInactive") public String includeInactive;
    }
}
