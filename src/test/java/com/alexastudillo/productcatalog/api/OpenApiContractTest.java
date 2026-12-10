package com.alexastudillo.productcatalog.api;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.ws.rs.Path;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import static org.junit.jupiter.api.Assertions.*;

class OpenApiContractTest {
    @Test
    void sharedContractHasNoUndocumentedBusinessResources() throws Exception {
        var contract = Files.readString(java.nio.file.Path.of("src/main/resources/META-INF/openapi.yaml"));
        assertTrue(contract.startsWith("openapi: 3.1.0"));
        var resources = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.alexastudillo.productcatalog.api");
        for (var resource : resources) {
            if (resource.isAnnotatedWith(Path.class)) {
                assertTrue(contract.contains(resource.getAnnotationOfType(Path.class).value()),
                        "Missing resource: " + resource.getName());
            }
        }
        assertTrue(contract.contains("Authorized-Company-Ids"));
        assertTrue(contract.contains("required: [status, code, data]"));
    }
}
