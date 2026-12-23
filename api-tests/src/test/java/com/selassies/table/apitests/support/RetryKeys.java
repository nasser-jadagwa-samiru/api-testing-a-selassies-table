package com.selassies.table.apitests.support;

import java.util.UUID;

// The key a client sends so that the API can recognise a repeated request.
public final class RetryKeys {

    public static final String KEY_HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotency-Replayed";

    private RetryKeys() {
    }

    public static String newKeyOfLength(int length) {
        String key = newKey();
        return key + "-".repeat(length - key.length());
    }

    // New every time, so a second run is never mistaken for a retry of the first.
    public static String newKey() {
        return UUID.randomUUID().toString();
    }
}
