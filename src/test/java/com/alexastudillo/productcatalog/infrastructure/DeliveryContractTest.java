package com.alexastudillo.productcatalog.infrastructure;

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
    @Test void privateDeploymentHasNoPublishedPortsAndTelemetryIsOptIn() throws Exception {
        var quadlet=Files.readString(Path.of("deployment/quadlet/product-catalog-service.container.template"));
        assertFalse(quadlet.lines().anyMatch(line -> line.startsWith("PublishPort=")));
        var config=Files.readString(Path.of("src/main/resources/application.properties"));
        assertTrue(config.contains("quarkus.otel.sdk.disabled=${OTEL_SDK_DISABLED:true}"));
    }
}
