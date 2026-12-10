package com.alexastudillo.productcatalog.application;

import java.time.Instant;

@FunctionalInterface
public interface Clock {
    Instant now();
}
