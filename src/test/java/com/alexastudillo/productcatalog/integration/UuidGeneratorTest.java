package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.TransactionPort;
import com.alexastudillo.productcatalog.application.UuidGenerator;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(InfrastructureProfile.class)
@QuarkusTestResource(value = IsolatedInfrastructure.class, restrictToAnnotatedClass = true)
class UuidGeneratorTest {
    @Inject TransactionPort transactions;
    @Inject UuidGenerator ids;
    @Test @RunOnVertxContext
    void generatesUuidV7InsideReactiveTransaction(UniAsserter asserter) {
        asserter.assertThat(() -> transactions.write(ids::next), id -> assertEquals(7, id.version()));
    }
}
