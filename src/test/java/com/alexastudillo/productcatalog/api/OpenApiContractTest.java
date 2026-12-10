package com.alexastudillo.productcatalog.api;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.ws.rs.*;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import java.nio.file.Files;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class OpenApiContractTest {
    @Test void sharedContractMatchesEveryBusinessRouteAndMethod() throws Exception {
        var text=Files.readString(java.nio.file.Path.of("src/main/resources/META-INF/openapi.yaml"));
        Map<?,?> contract=new Yaml().load(text);
        assertEquals("3.1.0",contract.get("openapi"));
        var paths=(Map<?,?>)contract.get("paths");
        var implemented=new HashSet<String>();
        var resources=new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.alexastudillo.productcatalog.api");
        for(var resource:resources) {
            if(!resource.isAnnotatedWith(Path.class)) continue;
            var root=resource.getAnnotationOfType(Path.class).value();
            for(var method:resource.getMethods()) {
                String verb=method.isAnnotatedWith(GET.class)?"get":method.isAnnotatedWith(POST.class)?"post":
                        method.isAnnotatedWith(PUT.class)?"put":method.isAnnotatedWith(PATCH.class)?"patch":
                                method.isAnnotatedWith(DELETE.class)?"delete":null;
                if(verb==null) continue;
                var path=root+(method.isAnnotatedWith(Path.class)?method.getAnnotationOfType(Path.class).value():"");
                assertTrue(paths.containsKey(path),"Missing path: "+path);
                assertTrue(((Map<?,?>)paths.get(path)).containsKey(verb),"Missing operation: "+verb+" "+path);
                assertTrue(implemented.add(verb+" "+path),"Duplicate operation: "+verb+" "+path);
                boolean multiCompany = verb.equals("post")
                        && Set.of("/api/v1/catalog-items/search","/api/v1/catalog-items/group").contains(path);
                assertEquals(multiCompany,method.isAnnotatedWith(MultiCompanyQuery.class),
                        "Incorrect company selection policy: "+verb+" "+path);
            }
        }
        paths.forEach((path,value)->((Map<?,?>)value).keySet().stream().filter(key->Set.of("get","post","put","patch","delete").contains(key))
                .forEach(verb->assertTrue(implemented.contains(verb+" "+path),"Unimplemented operation: "+verb+" "+path)));
        assertTrue(text.contains("Authorized-Company-Ids"));
    }
}
