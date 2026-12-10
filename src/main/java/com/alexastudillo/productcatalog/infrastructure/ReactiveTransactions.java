package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.TransactionPort;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.function.Supplier;

@ApplicationScoped
public class ReactiveTransactions implements TransactionPort {
    public <T> Uni<T> write(Supplier<Uni<T>> operation) {
        return Panache.withTransaction(operation).onFailure().transform(SqlFailures::translate);
    }
    public <T> Uni<T> read(Supplier<Uni<T>> operation) {
        return Panache.withSession(operation).onFailure().transform(SqlFailures::translate);
    }
}
