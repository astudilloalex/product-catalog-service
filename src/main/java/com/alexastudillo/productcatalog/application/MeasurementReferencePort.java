package com.alexastudillo.productcatalog.application;

import io.smallrye.mutiny.Uni;

public interface MeasurementReferencePort {
    record UnitReference(String code, String dimension) {}
    Uni<UnitReference> requireActiveUnit(String code);
    default Uni<UnitReference> requireDimension(String code, String dimension) {
        return requireActiveUnit(code).map(unit -> {
            if (!unit.dimension().equals(dimension)) throw CatalogException.invalid("UNSUPPORTED_UNIT_DIMENSION");
            return unit;
        });
    }
}
