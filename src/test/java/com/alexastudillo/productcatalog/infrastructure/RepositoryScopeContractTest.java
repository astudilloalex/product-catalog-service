package com.alexastudillo.productcatalog.infrastructure;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class RepositoryScopeContractTest {
    @Test void businessAdaptersDoNotUseUnscopedPanacheConvenienceQueries() throws Exception {
        var root=Path.of("src/main/java/com/alexastudillo/productcatalog/infrastructure");
        var forbidden=Pattern.compile("\\b(findById|listAll|deleteAll|streamAll)\\s*\\(");
        try(var paths=Files.walk(root)) {
            for(var path:paths.filter(file->file.getFileName().toString().endsWith("Repository.java")).toList()) {
                var source=Files.readString(path);
                assertFalse(forbidden.matcher(source).find(),"Unscoped repository operation: "+path);
                assertTrue(source.contains("companyId") || source.contains("company_id") || source.contains("key.company()"),
                        "Repository must carry explicit company scope: "+path);
            }
        }
    }
}
