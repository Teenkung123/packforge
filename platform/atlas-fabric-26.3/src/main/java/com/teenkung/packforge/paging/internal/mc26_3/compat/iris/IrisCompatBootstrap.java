package com.teenkung.packforge.paging.internal.mc26_3.compat.iris;

import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Isolated entry point loaded only when Iris and Sodium pass the early
 * compatibility gate.
 */
public final class IrisCompatBootstrap {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean();

    private IrisCompatBootstrap() {
    }

    public static void register(EarlyCompatibilitySnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (!snapshot.activationPlan().iris() || !snapshot.activationPlan().sodium()) {
            throw new IllegalStateException("Iris bootstrap invoked without the Iris/Sodium bridge");
        }
        if (!snapshot.modVersions().containsKey("iris") || !snapshot.modVersions().containsKey("sodium")) {
            throw new IllegalStateException("Iris bootstrap invoked without both mods in the early snapshot");
        }
        if (REGISTERED.compareAndSet(false, true)) {
            IrisCompatDiagnostics.recordRegistered();
        }
    }
}
