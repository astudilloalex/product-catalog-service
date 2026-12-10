package com.alexastudillo.productcatalog.application;

import io.smallrye.mutiny.Uni;
import java.util.UUID;

public interface UuidGenerator {
    Uni<UUID> next();
}
