package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Records render-time terrain violations without ever initiating another
 * resource reload. Hints are consumed by a later, externally initiated reload.
 */
public final class LateTranslucentViolationTracker {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_PACK_FINGERPRINTS = 32;
    private static final Map<String, State> STATES = new LinkedHashMap<>();
    private static String activeFingerprint = "uninitialized";

    private LateTranslucentViolationTracker() {
    }

    public static synchronized void beginExternalReload(String packFingerprint) {
        activeFingerprint = Objects.requireNonNull(packFingerprint, "packFingerprint");
        state(packFingerprint).attempts++;
    }

    public static synchronized boolean shouldPin(Identifier spriteId) {
        return state(activeFingerprint).latePins.contains(spriteId);
    }

    /** A prior violation disables terrain paging on the next external reload. */
    public static synchronized boolean terrainPagingAllowed() {
        return !state(activeFingerprint).terrainPagingDisabled;
    }

    public static void recordViolation(Identifier spriteId, int pageIndex) {
        String fingerprint;
        boolean newPin;
        boolean disabled;
        synchronized (LateTranslucentViolationTracker.class) {
            fingerprint = activeFingerprint;
            State state = state(fingerprint);
            state.violationCount++;
            newPin = state.latePins.add(Objects.requireNonNull(spriteId, "spriteId"));
            if (state.firstViolationAttempt == Long.MIN_VALUE) {
                state.firstViolationAttempt = state.attempts;
            } else if (state.attempts > state.firstViolationAttempt) {
                state.terrainPagingDisabled = true;
            }
            // Never repair the current transaction by starting another reload.
            // A future user/server/F3+T reload uses the persisted pin hint.
            disabled = state.terrainPagingDisabled;
        }
        if (newPin) {
            LOGGER.error("Translucent terrain sprite {} reached physical page {} for resource-pack fingerprint {}. "
                            + "The unsafe quad was skipped; no automatic resource reload will be requested. {}",
                    spriteId, pageIndex, fingerprint,
                    disabled
                            ? "Terrain paging will remain disabled for the next external reload."
                            : "The sprite will be pinned on the next external reload.");
        }
    }

    public static synchronized Snapshot snapshot() {
        State state = state(activeFingerprint);
        return new Snapshot(activeFingerprint, state.attempts, state.violationCount,
                state.terrainPagingDisabled, Set.copyOf(state.latePins));
    }

    static synchronized void resetForTests() {
        STATES.clear();
        activeFingerprint = "uninitialized";
    }

    private static State state(String fingerprint) {
        State existing = STATES.get(fingerprint);
        if (existing != null) return existing;
        if (STATES.size() >= MAX_PACK_FINGERPRINTS) {
            STATES.remove(STATES.keySet().iterator().next());
        }
        State created = new State();
        STATES.put(fingerprint, created);
        return created;
    }

    public record Snapshot(String packFingerprint, long externalReloadAttempts, long violationCount,
                           boolean terrainPagingDisabled, Set<Identifier> pinHints) {
    }

    private static final class State {
        private final Set<Identifier> latePins = new LinkedHashSet<>();
        private long attempts;
        private long violationCount;
        private long firstViolationAttempt = Long.MIN_VALUE;
        private boolean terrainPagingDisabled;
    }
}
