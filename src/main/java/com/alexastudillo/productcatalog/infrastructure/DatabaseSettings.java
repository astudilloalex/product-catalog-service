package com.alexastudillo.productcatalog.infrastructure;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.time.Duration;

@ConfigMapping(prefix="product-catalog.database")
public interface DatabaseSettings {
    @WithDefault("2s") Duration lockTimeout();
    @WithDefault("10s") Duration statementTimeout();
    @WithDefault("30s") Duration operationTimeout();
}
