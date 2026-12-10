package com.alexastudillo.productcatalog.application;

import io.smallrye.mutiny.Uni;
import java.util.function.Supplier;

/** Bounded reactive transactions; never automatically retry uncertain outcomes. */
public interface TransactionPort {
    <T> Uni<T> write(Supplier<Uni<T>> operation);
    <T> Uni<T> read(Supplier<Uni<T>> operation);
}
