package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import java.util.Map;

public class IsolatedInfrastructure implements QuarkusTestResourceLifecycleManager {
    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19");
    private final RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4.3-management");
    private static String rabbitUri;

    @Override
    public Map<String, String> start() {
        postgres.start();
        try {
            rabbit.start();
            rabbitUri = rabbit.getAmqpUrl();
            return Map.of(
                    "quarkus.datasource.jdbc.url", postgres.getJdbcUrl(),
                    "quarkus.datasource.reactive.url", postgres.getJdbcUrl().replace("jdbc:", ""),
                    "quarkus.datasource.username", postgres.getUsername(),
                    "quarkus.datasource.password", postgres.getPassword(),
                    "quarkus.flyway.username", postgres.getUsername(),
                    "quarkus.flyway.password", postgres.getPassword(),
                    "rabbitmq-host", rabbit.getHost(),
                    "rabbitmq-port", String.valueOf(rabbit.getAmqpPort()),
                    "rabbitmq-username", rabbit.getAdminUsername(),
                    "rabbitmq-password", rabbit.getAdminPassword());
        } catch (RuntimeException exception) {
            stop();
            throw exception;
        }
    }

    static String rabbitUri() {
        return rabbitUri;
    }

    @Override
    public void stop() {
        try {
            rabbit.stop();
        } finally {
            postgres.stop();
        }
    }
}
