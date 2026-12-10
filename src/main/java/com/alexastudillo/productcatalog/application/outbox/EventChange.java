package com.alexastudillo.productcatalog.application.outbox;
import java.util.Map;
import java.util.UUID;

public record EventChange(UUID aggregateId, String aggregateType, EventType eventType, Map<String, Object> payload) {
    public EventChange { payload = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(payload)); }
}
