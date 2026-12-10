package com.alexastudillo.productcatalog.infrastructure.outbox;
import com.alexastudillo.productcatalog.application.outbox.OutboxMode;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.time.Duration;

@ConfigMapping(prefix = "product-catalog.outbox")
public interface OutboxSettings {
    @WithDefault("disabled") OutboxMode mode();
    @WithDefault("5s") Duration pollInterval();
    @WithDefault("20") int batch();
    @WithDefault("5s") Duration publishTimeout();
    @WithDefault("3m") Duration lease();
    @WithDefault("2s") Duration initialBackoff();
    @WithDefault("5m") Duration maxBackoff();
    @WithDefault("8") int maxAttempts();
    @WithDefault("product-catalog.events") String exchange();
    @WithDefault("{eventType}") String routingKey();
}
