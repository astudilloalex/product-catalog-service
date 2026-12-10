package com.alexastudillo.productcatalog.infrastructure.health;

import io.smallrye.health.api.AsyncHealthCheck;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;
import java.time.Duration;

@Readiness
@ApplicationScoped
public class CatalogDatabaseReadiness implements AsyncHealthCheck {
    @Inject PgPool pool;
    public Uni<HealthCheckResponse> call() {
        return pool.query("select 1").execute().ifNoItem().after(Duration.ofSeconds(2)).fail()
                .map(rows -> HealthCheckResponse.up("catalog-database"))
                .onFailure().recoverWithItem(HealthCheckResponse.down("catalog-database"));
    }
}
