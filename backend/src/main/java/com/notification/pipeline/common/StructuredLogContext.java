package com.notification.pipeline.common;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.MDC;

public final class StructuredLogContext implements AutoCloseable {

    private final Map<String, String> previousValues = new HashMap<>();
    private final Set<String> addedKeys = new HashSet<>();

    private StructuredLogContext() {
    }

    public static StructuredLogContext open() {
        return new StructuredLogContext();
    }

    public StructuredLogContext put(String key, Object value) {
        if (value == null) {
            return this;
        }
        String previousValue = MDC.get(key);
        if (previousValue == null) {
            addedKeys.add(key);
        } else {
            previousValues.put(key, previousValue);
        }
        MDC.put(key, String.valueOf(value));
        return this;
    }

    @Override
    public void close() {
        previousValues.forEach(MDC::put);
        addedKeys.forEach(MDC::remove);
    }
}
