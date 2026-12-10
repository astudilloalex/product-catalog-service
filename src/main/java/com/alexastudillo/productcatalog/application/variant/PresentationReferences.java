package com.alexastudillo.productcatalog.application.variant;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.domain.variant.VariantDetails;
import io.smallrye.mutiny.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.*;

@ApplicationScoped
public class PresentationReferences {
    @Inject MeasurementReferencePort measurement;
    public Set<String> codes(VariantDetails details) {
        var values=new TreeSet<String>();values.add(details.unitOfMeasureCode());
        if(details.contentUnitOfMeasureCode()!=null) values.add(details.contentUnitOfMeasureCode());
        return values;
    }
    public Uni<Void> validate(Set<String> codes) {
        return Multi.createFrom().iterable(codes).onItem().transformToUniAndConcatenate(code ->
                measurement.requireActiveUnit(code).invoke(unit -> {
                    if(!code.equals(unit.code())) throw new CatalogException(CatalogException.Kind.BAD_DEPENDENCY,"INVALID_MEASUREMENT_RESPONSE");
                })).collect().asList().replaceWithVoid();
    }
}
