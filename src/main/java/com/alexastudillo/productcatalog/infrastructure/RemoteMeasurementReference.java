package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import io.quarkus.arc.profile.UnlessBuildProfile;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
@UnlessBuildProfile("dev")
public class RemoteMeasurementReference implements MeasurementReferencePort {
    private final MeasurementClient client;
    private final RequestContext context;
    private final ObjectReader reader;

    @Inject
    public RemoteMeasurementReference(@RestClient MeasurementClient client, RequestContext context, ObjectMapper mapper) {
        this.client = client;
        this.context = context;
        this.reader = mapper.readerFor(JsonNode.class).with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
                DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    @Override
    public Uni<UnitReference> requireActiveUnit(String code) {
        var lookup = MeasurementLookup.from(code, context);
        return client.resolve(MeasurementLookup.SYSTEM, lookup.code(), lookup.processId(), lookup.actor())
                .onFailure().transform(error -> unavailable())
                .map(response -> validate(lookup, response));
    }

    private UnitReference validate(MeasurementLookup lookup, Response response) {
        try (response) {
            return readResult(lookup, response);
        }
    }

    private UnitReference readResult(MeasurementLookup lookup, Response response) {
        int status = response.getStatus();
        if (status >= 500) throw unavailable();
        if (!lookup.processId().equals(response.getHeaderString("Process-Id"))) throw badResponse();
        return switch (status) {
            case 200 -> resolvedUnit(lookup.code(), readEnvelope(response));
            case 404 -> throw unknownUnit(readEnvelope(response));
            default -> throw badResponse();
        };
    }

    private JsonNode readEnvelope(Response response) {
        if (!response.hasEntity()) throw badResponse();
        try {
            // Quarkus leaves non-2xx bodies buffered until readEntity decodes them.
            JsonNode envelope = reader.readTree(response.readEntity(String.class));
            var value = envelope.path("status");
            if (!value.isInt() || value.intValue() != response.getStatus()) throw badResponse();
            return envelope;
        } catch (JsonProcessingException | ProcessingException invalidJson) {
            throw badResponse();
        }
    }

    private CatalogException unknownUnit(JsonNode envelope) {
        if (!"UNKNOWN_UNIT".equals(envelope.path("code").textValue())) return badResponse();
        return CatalogException.invalid("UNKNOWN_UNIT");
    }

    private UnitReference resolvedUnit(String code, JsonNode envelope) {
        if (!"MEASUREMENT_UNIT_RESOLVED".equals(envelope.path("code").textValue())) throw badResponse();
        var data = envelope.path("data");
        var identifier = data.path("identifier");
        if (!MeasurementLookup.SYSTEM.equals(identifier.path("system").textValue())) throw badResponse();
        if (!code.equals(identifier.path("code").textValue())) throw badResponse();
        return activeUnit(code, data);
    }

    private UnitReference activeUnit(String code, JsonNode data) {
        var kind = data.path("quantityKind").textValue();
        if (kind == null || !kind.matches("[A-Z][A-Z0-9_]{0,63}")) throw badResponse();
        var active = data.path("active");
        if (!active.isBoolean()) throw badResponse();
        if (!active.booleanValue()) throw CatalogException.invalid("INACTIVE_UNIT");
        return new UnitReference(code, kind);
    }

    private CatalogException unavailable() {
        return new CatalogException(CatalogException.Kind.UNAVAILABLE, "MEASUREMENT_UNAVAILABLE");
    }

    private CatalogException badResponse() {
        return new CatalogException(CatalogException.Kind.BAD_DEPENDENCY, "INVALID_MEASUREMENT_RESPONSE");
    }
}
