package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.server.packs.resources.ResourceManager;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Deduplicates hook activity belonging to one ResourceManager transaction.
 * It deliberately has no timing/debounce behaviour: a distinct external
 * ResourceManager is always a new resource reload.
 */
public final class SingleApplyGate {

    private final Map<ResourceManager, ReloadState> active =
            Collections.synchronizedMap(new IdentityHashMap<>());
    private ReloadState latest;
    private long nextIdentity;
    private long totalPrepareCalls;
    private long totalContextsCreated;
    private long totalCommits;
    // Kept as an explicit invariant for diagnostics. No production path may increment it.
    private long automaticReloadRequests;

    public synchronized ExternalReloadIdentity acquire(ResourceManager resources, String packFingerprint) {
        totalPrepareCalls++;
        ReloadState state = active.get(Objects.requireNonNull(resources, "resources"));
        if (state != null) {
            state.prepareCalls++;
            return state.identity;
        }
        ExternalReloadIdentity identity =
                new ExternalReloadIdentity(++nextIdentity, Objects.requireNonNull(packFingerprint, "packFingerprint"));
        state = new ReloadState(identity);
        active.put(resources, state);
        latest = state;
        totalContextsCreated++;
        return identity;
    }

    public synchronized void commit(ResourceManager resources) {
        ReloadState state = active.get(resources);
        if (state != null && state.commits == 0) {
            state.commits++;
            totalCommits++;
        }
    }

    public synchronized void finish(ResourceManager resources) {
        active.remove(resources);
    }

    public synchronized Snapshot snapshot() {
        ReloadState state = latest;
        return new Snapshot(
                totalPrepareCalls,
                totalContextsCreated,
                totalCommits,
                active.size(),
                state == null ? 0 : state.identity.id(),
                state == null ? "" : state.identity.packFingerprint(),
                state == null ? 0 : state.prepareCalls,
                state == null ? 0 : 1,
                state == null ? 0 : state.commits,
                automaticReloadRequests
        );
    }

    public synchronized void resetForTests() {
        active.clear();
        latest = null;
        nextIdentity = 0;
        totalPrepareCalls = 0;
        totalContextsCreated = 0;
        totalCommits = 0;
        automaticReloadRequests = 0;
    }

    public record Snapshot(long totalPrepareCalls, long totalContextsCreated, long totalCommits,
                           long activeReloads, long latestExternalReloadId, String latestPackFingerprint,
                           long latestPrepareCalls, long latestContextsCreated, long latestCommits,
                           long automaticReloadRequests) {
    }

    private static final class ReloadState {
        private final ExternalReloadIdentity identity;
        private long prepareCalls = 1;
        private long commits;

        private ReloadState(ExternalReloadIdentity identity) {
            this.identity = identity;
        }
    }
}
