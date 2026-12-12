package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class EarlyCompatibilityState {

    private static final AtomicReference<EarlyCompatibilitySnapshot> SNAPSHOT = new AtomicReference<>();

    private EarlyCompatibilityState() {
    }

    public static void publish(EarlyCompatibilitySnapshot snapshot) {
        SNAPSHOT.compareAndSet(null, snapshot);
    }

    public static Optional<EarlyCompatibilitySnapshot> snapshot() {
        return Optional.ofNullable(SNAPSHOT.get());
    }
}
