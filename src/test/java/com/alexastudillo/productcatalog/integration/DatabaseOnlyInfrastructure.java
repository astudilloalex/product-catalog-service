package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.util.Map;

public class DatabaseOnlyInfrastructure implements QuarkusTestResourceLifecycleManager {
    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19");
    @Override public Map<String, String> start() {
        postgres.start();
        return Map.of("quarkus.datasource.jdbc.url", postgres.getJdbcUrl(),
                "quarkus.datasource.reactive.url", postgres.getJdbcUrl().replace("jdbc:", ""),
                "quarkus.datasource.username", postgres.getUsername(),
                "quarkus.datasource.password", postgres.getPassword(),
                "quarkus.flyway.username", postgres.getUsername(),
                "quarkus.flyway.password", postgres.getPassword(),
                "rabbitmq-host", "localhost", "rabbitmq-port", "1",
                "rabbitmq-username", "", "rabbitmq-password", "");
    }
    @Override public void stop() { postgres.stop(); }
}
