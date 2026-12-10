package com.alexastudillo.productcatalog.application.outbox;
import java.util.UUID;

/** Database lease timestamp and attempt together fence a claim. */
public record ClaimedEvent(UUID id, String eventType, String body, int attempt, String lease) {}
