package com.alexastudillo.productcatalog.application.outbox;
public enum OutboxMode {
    DISABLED, STORED_ONLY, PUBLISHED;
    public boolean stores() { return this != DISABLED; }
    public boolean publishes() { return this == PUBLISHED; }
}
