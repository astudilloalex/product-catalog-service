package com.alexastudillo.productcatalog.infrastructure.health;

import com.alexastudillo.productcatalog.infrastructure.outbox.ConfirmedRabbitPublisher;
import com.alexastudillo.productcatalog.infrastructure.outbox.OutboxSettings;
import io.smallrye.health.api.AsyncHealthCheck;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;

@Readiness
@ApplicationScoped
public class CatalogBrokerReadiness implements AsyncHealthCheck {
    @Inject OutboxSettings settings;
    @Inject ConfirmedRabbitPublisher publisher;

    public Uni<HealthCheckResponse> call() {
        if (!settings.mode().publishes()) return Uni.createFrom().item(HealthCheckResponse.up("catalog-broker"));
        return publisher.ready().map(ready -> HealthCheckResponse.named("catalog-broker").status(ready).build());
    }
}
