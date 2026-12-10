package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.arc.profile.IfBuildProfile;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;

@ApplicationScoped
@IfBuildProfile("dev")
public class DevMeasurementFixture implements MeasurementReferencePort {
    private static final Map<String, String> UNITS = Map.of(
            "EA", "COUNT", "KG", "MASS", "G", "MASS", "L", "VOLUME", "ML", "VOLUME", "M", "LENGTH",
            "KGM", "MASS", "LBR", "MASS", "LTR", "VOLUME", "HUR", "TIME");
    @Override public Uni<UnitReference> requireActiveUnit(String code) {
        var normalized = CodePolicy.normalize(code, 16);
        var dimension = UNITS.get(normalized);
        if (dimension == null) return Uni.createFrom().failure(CatalogException.invalid("UNKNOWN_UNIT"));
        return Uni.createFrom().item(new UnitReference(normalized, dimension));
    }
}
