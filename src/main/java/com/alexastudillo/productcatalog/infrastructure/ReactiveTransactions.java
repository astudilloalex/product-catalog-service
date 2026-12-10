package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.quarkus.runtime.Startup;
import io.smallrye.mutiny.Uni;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.function.Supplier;
import java.util.concurrent.TimeUnit;
import io.micrometer.core.instrument.MeterRegistry;

@Startup
@ApplicationScoped
public class ReactiveTransactions implements TransactionPort {
    @Inject DatabaseSettings settings;
    @Inject MeterRegistry metrics;
    private DatabaseTimeoutPolicy policy;
    @PostConstruct void initialize() {
        policy=new DatabaseTimeoutPolicy(settings.lockTimeout(),settings.statementTimeout(),settings.operationTimeout());
    }
    public <T> Uni<T> write(Supplier<Uni<T>> operation) { return run(operation, "write"); }
    public <T> Uni<T> read(Supplier<Uni<T>> operation) { return run(operation, "read"); }

    private <T> Uni<T> run(Supplier<Uni<T>> operation, String kind) {
        return Uni.createFrom().deferred(() -> measured(operation,kind));
    }
    private <T> Uni<T> measured(Supplier<Uni<T>> operation, String kind) {
        long start = System.nanoTime();
        // A transaction-local policy applies to reads and writes and never leaks to a pooled connection.
        return Uni.createFrom().<T>deferred(() -> Panache.withTransaction(() -> configure().chain(() -> operation.get())))
                .ifNoItem().after(policy.operation()).failWith(() ->
                        new CatalogException(CatalogException.Kind.UNAVAILABLE,"DATABASE_TIMEOUT"))
                .onFailure().transform(SqlFailures::translate)
                .onItemOrFailure().invoke((item, failure) -> metrics.timer("catalog.database.operation",
                        "kind", kind, "outcome", failure == null ? "success" : "failure")
                        .record(System.nanoTime() - start, TimeUnit.NANOSECONDS));
    }
    private Uni<Void> configure() {
        return Panache.getSession().chain(session -> session.createNativeQuery("""
            select set_config('lock_timeout',:lock,true),
                   set_config('statement_timeout',:statement,true),
                   set_config('transaction_timeout',:operation,true)
            """,Object[].class).setParameter("lock",policy.lockSetting()).setParameter("statement",policy.statementSetting())
                .setParameter("operation",policy.operationSetting()).getSingleResult()).replaceWithVoid();
    }
}
