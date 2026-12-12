package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.TerrainSemanticAdvisor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reload-identity keyed handoff between model discovery and atlas planning. */
public final class TerrainSemanticUsageCoordinator {
    private static final TerrainSemanticUsageCoordinator INSTANCE = new TerrainSemanticUsageCoordinator();
    private final Map<ExternalReloadIdentity, TerrainSemanticUsageAttempt> attempts = new LinkedHashMap<>();

    public static TerrainSemanticUsageCoordinator instance() {
        return INSTANCE;
    }

    public synchronized TerrainSemanticUsageAttempt begin(
            ExternalReloadIdentity identity,
            List<TerrainSemanticAdvisor> advisors
    ) {
        return attempts.computeIfAbsent(identity, ignored -> new TerrainSemanticUsageAttempt(identity, advisors));
    }

    /**
     * ModelManager has no reload identity parameter. A normal client has one
     * model reload at a time; ambiguity is rejected instead of binding evidence
     * to the wrong external reload.
     */
    public synchronized TerrainSemanticUsageAttempt claimForModelDiscovery() {
        List<TerrainSemanticUsageAttempt> pending = attempts.values().stream()
                .filter(attempt -> !attempt.snapshot().isDone())
                .toList();
        if (pending.isEmpty()) {
            return null;
        }
        if (pending.size() != 1) {
            IllegalStateException failure = new IllegalStateException(
                    "Ambiguous concurrent model discovery for " + pending.size() + " external reloads"
            );
            pending.forEach(attempt -> attempt.fail(failure));
            return null;
        }
        return pending.getFirst();
    }

    public synchronized void finish(ExternalReloadIdentity identity) {
        attempts.remove(identity);
    }
}
