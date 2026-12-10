package com.alexastudillo.productcatalog.infrastructure.health;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Liveness;

@Liveness
@ApplicationScoped
public class CatalogLiveness implements HealthCheck {
    public HealthCheckResponse call() {
        return HealthCheckResponse.up("catalog-service");
    }
}
