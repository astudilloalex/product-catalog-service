package com.alexastudillo.productcatalog.infrastructure.outbox;

import com.alexastudillo.productcatalog.application.*;
import com.alexastudillo.productcatalog.application.outbox.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.enterprise.event.Observes;
import io.quarkus.runtime.StartupEvent;
import org.eclipse.microprofile.config.Config;

@ApplicationScoped
public class OutboxComponents {
    @Produces @ApplicationScoped
    OutboxPort writer(OutboxSettings settings, OutboxStore store, UuidGenerator ids, Clock clock, RequestContext context) {
        return new OutboxWriter(settings.mode(), store, ids, clock, context);
    }

    void validate(@Observes StartupEvent event, OutboxSettings settings, Config config) {
        if (settings.mode().publishes()) {
            for (var key : java.util.List.of("rabbitmq-username", "rabbitmq-password")) {
                if (config.getOptionalValue(key, String.class).filter(value -> !value.isBlank()).isEmpty()) {
                    throw new IllegalArgumentException("Published outbox requires broker credentials");
                }
            }
        }
        new RetryPolicy(settings.initialBackoff(), settings.maxBackoff(), settings.maxAttempts());
        if (settings.batch() < 1 || settings.batch() > 100 || settings.pollInterval().compareTo(java.time.Duration.ofSeconds(1)) < 0
                || settings.publishTimeout().isZero()
                || settings.publishTimeout().isNegative() || settings.publishTimeout().toMillis() > Integer.MAX_VALUE || settings.lease().compareTo(settings.publishTimeout().multipliedBy(settings.batch() + 1L)) <= 0
                || settings.exchange().isBlank() || settings.exchange().length() > 255
                || !settings.routingKey().matches("[a-zA-Z0-9._-]*\\{eventType}[a-zA-Z0-9._-]*")) {
            throw new IllegalArgumentException("Invalid outbox publication settings");
        }
    }
}
