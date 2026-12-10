package com.alexastudillo.productcatalog.infrastructure.outbox;

import com.alexastudillo.productcatalog.application.outbox.*;
import com.rabbitmq.client.*;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.core.Vertx;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

@ApplicationScoped
public class ConfirmedRabbitPublisher implements EventPublisher {
    @Inject Vertx vertx;
    @Inject OutboxSettings settings;
    @ConfigProperty(name="rabbitmq-host") String host;
    @ConfigProperty(name="rabbitmq-port") int port;
    @ConfigProperty(name="rabbitmq-username", defaultValue="") java.util.Optional<String> username;
    @ConfigProperty(name="rabbitmq-password", defaultValue="") java.util.Optional<String> password;
    private Connection connection;

    private record Attempt(Channel channel, CompletableFuture<Void> confirmation) {}

    @Override public Uni<Void> publish(ClaimedEvent event) {
        var context = vertx.getOrCreateContext();
        return vertx.executeBlocking(() -> begin(event), false)
                .chain(attempt -> Uni.createFrom().completionStage(attempt.confirmation())
                        .ifNoItem().after(settings.publishTimeout()).fail()
                        .emitOn(task -> context.runOnContext(task))
                        .eventually(() -> vertx.executeBlocking(() -> { abort(attempt.channel()); return null; }, false)));
    }

    private Attempt begin(ClaimedEvent event) throws Exception {
        var channel = connect().createChannel();
        try {
            channel.exchangeDeclare(settings.exchange(), BuiltinExchangeType.TOPIC, true);
            channel.confirmSelect();
            var confirmation = new CompletableFuture<Void>();
            channel.addReturnListener(returned -> confirmation.completeExceptionally(new IllegalStateException("UNROUTABLE")));
            channel.addConfirmListener((tag, multiple) -> confirmation.complete(null),
                    (tag, multiple) -> confirmation.completeExceptionally(new IllegalStateException("BROKER_NACK")));
            channel.addShutdownListener(signal -> confirmation.completeExceptionally(new IllegalStateException("BROKER_DISCONNECTED")));
            channel.basicPublish(settings.exchange(), settings.routingKey().replace("{eventType}", event.eventType()),
                    true, properties(event), event.body().getBytes(StandardCharsets.UTF_8));
            return new Attempt(channel, confirmation);
        } catch (Exception failure) {
            abort(channel);
            throw failure;
        }
    }

    private AMQP.BasicProperties properties(ClaimedEvent event) {
        return new AMQP.BasicProperties.Builder().messageId(event.id().toString())
                .contentType("application/json").deliveryMode(2).type(event.eventType()).build();
    }

    public Uni<Boolean> ready() {
        return vertx.executeBlocking(() -> connect().isOpen(), false)
                .ifNoItem().after(settings.publishTimeout()).fail()
                .onFailure().recoverWithItem(false);
    }

    private synchronized Connection connect() throws Exception {
        if (connection != null && connection.isOpen()) return connection;
        var factory = new ConnectionFactory();
        factory.setHost(host);
        factory.setPort(port);
        factory.setUsername(username.orElseThrow());
        factory.setPassword(password.orElseThrow());
        int timeout = Math.toIntExact(settings.publishTimeout().toMillis());
        factory.setConnectionTimeout(timeout);
        factory.setHandshakeTimeout(timeout);
        factory.setChannelRpcTimeout(timeout);
        factory.setAutomaticRecoveryEnabled(false);
        factory.useNio();
        connection = factory.newConnection("product-catalog-outbox");
        return connection;
    }

    private void abort(Channel channel) {
        try { channel.abort(); } catch (Exception ignored) { /* Channel already closed. */ }
    }

    @PreDestroy synchronized void shutdown() {
        if (connection != null) connection.abort();
    }
}
