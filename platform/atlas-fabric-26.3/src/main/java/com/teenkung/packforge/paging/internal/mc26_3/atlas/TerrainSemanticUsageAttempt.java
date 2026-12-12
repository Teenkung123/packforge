package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.TerrainSemanticAdvisor;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/** One externally identified reload's eventual semantic snapshot. */
public final class TerrainSemanticUsageAttempt {
    private final ExternalReloadIdentity reloadIdentity;
    private final List<TerrainSemanticAdvisor> advisors;
    private final CompletableFuture<TerrainSemanticUsageSnapshot> snapshot = new CompletableFuture<>();

    TerrainSemanticUsageAttempt(
            ExternalReloadIdentity reloadIdentity,
            List<TerrainSemanticAdvisor> advisors
    ) {
        this.reloadIdentity = Objects.requireNonNull(reloadIdentity, "reloadIdentity");
        this.advisors = List.copyOf(advisors);
    }

    public ExternalReloadIdentity reloadIdentity() { return reloadIdentity; }
    public List<TerrainSemanticAdvisor> advisors() { return advisors; }
    public CompletableFuture<TerrainSemanticUsageSnapshot> snapshot() { return snapshot; }
    public boolean complete(TerrainSemanticUsageSnapshot value) { return snapshot.complete(Objects.requireNonNull(value, "value")); }
    public boolean fail(Throwable failure) { return snapshot.completeExceptionally(Objects.requireNonNull(failure, "failure")); }
}
