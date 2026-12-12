package com.alexastudillo.productcatalog.infrastructure;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DeliveryContractTest {
    @Test void workflowIsReadOnlyAndContainerJobsAreOptIn() throws Exception {
        try (var reader=Files.newBufferedReader(Path.of(".github/workflows/ci.yml"))) {
            Map<?,?> workflow=new Yaml().load(reader);
            assertEquals(Map.of("contents","read"),workflow.get("permissions"));
            var jobs=(Map<?,?>)workflow.get("jobs");
            assertEquals(java.util.Set.of("build","integration","native"),jobs.keySet());
            for (var name: java.util.List.of("integration","native")) {
                var job=(Map<?,?>)jobs.get(name);
                assertTrue(job.get("if").toString().contains("workflow_dispatch"));
            }
        }
    }
    @Test void routingKeyPreservesLiteralBracesWithAndWithoutAnOverride() throws Exception {
        assertEquals("{eventType}", routingKey(Map.of()));
        assertEquals("prod.{eventType}", routingKey(Map.of("OUTBOX_ROUTING_KEY", "prod.{eventType}")));
    }

    private String routingKey(Map<String, String> overrides) throws Exception {
        var properties = Path.of("src/main/resources/application.properties").toUri().toURL();
        return new SmallRyeConfigBuilder()
                .addDefaultInterceptors()
                .withSources(new PropertiesConfigSource(properties),
                        new PropertiesConfigSource(overrides, "deployment", 300))
                .build().getValue("product-catalog.outbox.routing-key", String.class);
    }

    @Test void onlyApiIsPublishedOnLoopbackAndTelemetryIsOptIn() throws Exception {
        var quadlet=Files.readString(Path.of("deployment/quadlet/product-catalog-service.container.template"));
        assertEquals(java.util.List.of("PublishPort=127.0.0.1:8084:8080/tcp"),
                quadlet.lines().filter(line -> line.startsWith("PublishPort=")).toList());
        var config=Files.readString(Path.of("src/main/resources/application.properties"));
        assertTrue(config.contains("quarkus.otel.sdk.disabled=${OTEL_SDK_DISABLED:true}"));
    }
}
