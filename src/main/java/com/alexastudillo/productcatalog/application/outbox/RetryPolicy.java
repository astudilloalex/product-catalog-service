package com.alexastudillo.productcatalog.application.outbox;
import java.time.Duration;

public record RetryPolicy(Duration initial, Duration maximum, int maxAttempts) {
    public RetryPolicy {
        if (initial.isZero() || initial.isNegative() || maximum.compareTo(initial) < 0 || maxAttempts < 1) {
            throw new IllegalArgumentException("Invalid outbox retry settings");
        }
    }
    public Duration delay(int attempt) {
        var result = initial;
        for (int n = 1; n < attempt && result.compareTo(maximum) < 0; n++) {
            result = result.compareTo(maximum.dividedBy(2)) > 0 ? maximum : result.multipliedBy(2);
        }
        return result;
    }
    public boolean exhausted(int attempt) { return attempt >= maxAttempts; }
}
