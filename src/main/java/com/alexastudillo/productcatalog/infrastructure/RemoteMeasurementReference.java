package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.arc.profile.UnlessBuildProfile;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.resteasy.reactive.RestResponse;

@ApplicationScoped
@UnlessBuildProfile("dev")
public class RemoteMeasurementReference implements MeasurementReferencePort {
    private final MeasurementClient client;

    @Inject
    public RemoteMeasurementReference(@RestClient MeasurementClient client) { this.client = client; }

    @Override
    public Uni<UnitReference> requireActiveUnit(String code) {
        var normalized = CodePolicy.normalize(code, 16);
        return client.find(normalized)
                .onFailure().transform(this::providerFailure)
                .map(response -> validate(normalized, response));
    }

    private UnitReference validate(String code, RestResponse<MeasurementClient.UnitDto> response) {
        if (response.getStatus() == 404) throw CatalogException.invalid("UNKNOWN_UNIT");
        if (response.getStatus() >= 500) throw new CatalogException(CatalogException.Kind.UNAVAILABLE, "MEASUREMENT_UNAVAILABLE");
        if (response.getStatus() != 200) throw badResponse();
        var unit = response.getEntity();
        if (unit == null || !code.equals(unit.code()) || unit.dimension() == null ||
                unit.dimension().isBlank() || unit.active() == null) throw badResponse();
        if (!unit.active()) throw CatalogException.invalid("INACTIVE_UNIT");
        return new UnitReference(unit.code(), unit.dimension());
    }
    private CatalogException providerFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof com.fasterxml.jackson.core.JsonProcessingException) return badResponse();
        }
        return new CatalogException(CatalogException.Kind.UNAVAILABLE, "MEASUREMENT_UNAVAILABLE");
    }

    private CatalogException badResponse() {
        return new CatalogException(CatalogException.Kind.BAD_DEPENDENCY, "INVALID_MEASUREMENT_RESPONSE");
    }
}
