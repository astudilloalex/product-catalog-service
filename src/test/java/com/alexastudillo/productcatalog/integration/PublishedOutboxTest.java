package com.alexastudillo.productcatalog.integration;

import com.alexastudillo.productcatalog.application.TransactionPort;
import com.alexastudillo.productcatalog.application.outbox.*;
import com.alexastudillo.productcatalog.domain.CompanyId;
import io.quarkus.test.junit.*;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.vertx.*;
import io.vertx.mutiny.core.Vertx;
import io.vertx.mutiny.pgclient.PgPool;
import jakarta.inject.Inject;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
@QuarkusTest
@TestProfile(PublishedOutboxTest.Profile.class)
@QuarkusTestResource(value=IsolatedInfrastructure.class, restrictToAnnotatedClass=true)
class PublishedOutboxTest {
    public static class Profile extends InfrastructureProfile {
        @Override public Map<String,String> getConfigOverrides() {
            return Map.of("product-catalog.outbox.mode", "published", "product-catalog.outbox.poll-interval", "1s");
        }
    }
    @Inject TransactionPort transactions;
    @Inject OutboxStore store;
    @Inject PgPool pool;
    @Inject Vertx vertx;

    @io.quarkus.test.common.http.TestHTTPResource(value="health/ready", management=true)
    java.net.URL readiness;

    @Test void publishingModeChecksBroker() {
        io.restassured.RestAssured.given().get(readiness).then().statusCode(200)
                .body("checks.find { it.name == 'catalog-broker' }.status",org.hamcrest.Matchers.equalTo("UP"));
    }

    @Test @RunOnVertxContext
    void scheduledPublisherDeliversCommittedEvent(UniAsserter asserter) {
        var eventId = UUID.fromString("01900000-0000-7000-8000-000000000003");
        asserter.execute(() -> vertx.executeBlocking(() -> {
            var factory = new com.rabbitmq.client.ConnectionFactory();
            factory.setUri(IsolatedInfrastructure.rabbitUri());
            try (var connection = factory.newConnection(); var channel = connection.createChannel()) {
                channel.exchangeDeclare("product-catalog.events", "topic", true);
                channel.queueDeclare("published-test", true, false, false, null);
                channel.queueBind("published-test", "product-catalog.events", "catalog.#");
            }
            return null;
        }));
        var event = new OutboxEvent(eventId, new CompanyId(new UUID(0,1)),
                new EventChange(new UUID(0,2), "ITEM", EventType.ITEM_CREATED, Map.of("name","Item")),
                Instant.now(), new OutboxEvent.Headers("operator", new UUID(0,3)));
        asserter.execute(() -> transactions.write(() -> store.insert(event)));
        asserter.assertThat(() -> pool.query("select status::text as status from outbox_events").execute()
                .map(rows -> {
                    var status = rows.iterator().next().getString("status");
                    if (!status.equals("PUBLISHED")) throw new IllegalStateException("Waiting for publication");
                    return status;
                }).onFailure().retry().withBackOff(Duration.ofMillis(100), Duration.ofMillis(300)).atMost(40),
                status -> assertEquals("PUBLISHED", status));
        asserter.assertThat(() -> vertx.executeBlocking(() -> {
            var factory = new com.rabbitmq.client.ConnectionFactory();
            factory.setUri(IsolatedInfrastructure.rabbitUri());
            try (var connection = factory.newConnection(); var channel = connection.createChannel()) {
                return channel.basicGet("published-test", true).getProps().getMessageId();
            }
        }), id -> assertEquals(eventId.toString(), id));
    }
}
