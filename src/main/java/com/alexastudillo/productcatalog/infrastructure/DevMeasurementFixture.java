package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.arc.profile.IfBuildProfile;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Map;
import static java.util.Map.entry;

@ApplicationScoped
@IfBuildProfile("dev")
public class DevMeasurementFixture implements MeasurementReferencePort {
    private static final Map<String, String> UNITS = Map.ofEntries(
            entry("EA", "COUNT"),
            entry("KGM", "MASS"), entry("KG", "MASS"), entry("GRM", "MASS"), entry("LBR", "MASS"),
            entry("LTR", "VOLUME"), entry("MLT", "VOLUME"),
            entry("MTR", "LENGTH"), entry("KMT", "LENGTH"), entry("SMI", "LENGTH"),
            entry("SEC", "TIME"), entry("MIN", "TIME"), entry("HUR", "TIME"),
            entry("KEL", "TEMPERATURE"), entry("CEL", "TEMPERATURE"), entry("FAH", "TEMPERATURE"),
            entry("MTS", "SPEED"), entry("KMH", "SPEED"),
            entry("WTT", "POWER"), entry("KWT", "POWER"),
            entry("JOU", "ENERGY"), entry("KWH", "ENERGY"));
    private final RequestContext context;

    @Inject
    public DevMeasurementFixture(RequestContext context) { this.context = context; }

    @Override public Uni<UnitReference> requireActiveUnit(String code) {
        var normalized = MeasurementLookup.from(code, context).code();
        var dimension = UNITS.get(normalized);
        if (dimension == null) return Uni.createFrom().failure(CatalogException.invalid("UNKNOWN_UNIT"));
        return Uni.createFrom().item(new UnitReference(normalized, dimension));
    }
}
