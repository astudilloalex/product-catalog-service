package com.alexastudillo.productcatalog.infrastructure;

import com.alexastudillo.productcatalog.application.UuidGenerator;
import io.quarkus.hibernate.reactive.panache.Panache;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;

@ApplicationScoped
public class PostgresUuidGenerator implements UuidGenerator {
    public Uni<UUID> next() {
        return Panache.getSession().chain(session ->
                session.createNativeQuery("select uuidv7()", UUID.class).getSingleResult());
    }
}
