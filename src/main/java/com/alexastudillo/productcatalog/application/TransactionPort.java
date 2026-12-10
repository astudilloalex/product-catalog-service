package com.alexastudillo.productcatalog.application;

import io.smallrye.mutiny.Uni;
import java.util.function.Supplier;

public interface TransactionPort {
    <T> Uni<T> write(Supplier<Uni<T>> operation);
    <T> Uni<T> read(Supplier<Uni<T>> operation);
}
