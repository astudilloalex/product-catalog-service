package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.*;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.quarkus.runtime.Startup;
import io.smallrye.mutiny.Uni;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.function.Supplier;

@Startup
@ApplicationScoped
public class ReactiveTransactions implements TransactionPort {
    @Inject DatabaseSettings settings;
    private DatabaseTimeoutPolicy policy;
    @PostConstruct void initialize() {
        policy=new DatabaseTimeoutPolicy(settings.lockTimeout(),settings.statementTimeout(),settings.operationTimeout());
    }
    public <T> Uni<T> write(Supplier<Uni<T>> operation) { return run(operation); }
    public <T> Uni<T> read(Supplier<Uni<T>> operation) { return run(operation); }

    private <T> Uni<T> run(Supplier<Uni<T>> operation) {
        // A transaction-local policy applies to reads and writes and never leaks to a pooled connection.
        return Uni.createFrom().<T>deferred(() -> Panache.withTransaction(() -> configure().chain(() -> operation.get())))
                .ifNoItem().after(policy.operation()).failWith(() ->
                        new CatalogException(CatalogException.Kind.UNAVAILABLE,"DATABASE_TIMEOUT"))
                .onFailure().transform(SqlFailures::translate);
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
