package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class RuntimeHookAudit {

    private static final Map<String, AtomicLong> COUNTERS = new ConcurrentHashMap<>();

    private RuntimeHookAudit() {
    }

    public static void record(String hook) {
        COUNTERS.computeIfAbsent(hook, ignored -> new AtomicLong()).incrementAndGet();
    }

    public static Map<String, Long> snapshot() {
        return COUNTERS.entrySet().stream().collect(
                java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().get()
                )
        );
    }
}
