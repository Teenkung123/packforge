package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

public final class SodiumCompatDiagnostics {

    private static final AtomicLong ROUTED_QUADS = new AtomicLong();
    private static final AtomicLong LAZY_BUILDERS = new AtomicLong();
    private static final AtomicLong STALE_OUTPUTS = new AtomicLong();
    private static final AtomicLong REBUILD_REQUESTS = new AtomicLong();
    private static final AtomicLong FLUID_MODEL_VALIDATIONS = new AtomicLong();
    private static final AtomicLong CANONICAL_TRANSLUCENT_PASSTHROUGHS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_BUILD_AUDITS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_SPLIT_BUILDS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_INPUT_QUADS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_MESH_QUADS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_INDEX_QUADS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_MESH_UPLOADS = new AtomicLong();
    private static final AtomicLong TRANSLUCENT_BUILD_MISMATCHES = new AtomicLong();
    private static final AtomicLong FAILURES = new AtomicLong();
    private static final AtomicReference<String> LAST_FAILURE = new AtomicReference<>("");
    private static volatile boolean registered;

    private SodiumCompatDiagnostics() {
    }

    public static void recordRegistered() {
        registered = true;
    }

    public static void beginGeneration(long generation) {
        if (generation < 0) {
            throw new IllegalArgumentException("generation must not be negative");
        }
        ROUTED_QUADS.set(0);
        LAZY_BUILDERS.set(0);
        STALE_OUTPUTS.set(0);
        REBUILD_REQUESTS.set(0);
        FLUID_MODEL_VALIDATIONS.set(0);
        CANONICAL_TRANSLUCENT_PASSTHROUGHS.set(0);
        TRANSLUCENT_BUILD_AUDITS.set(0);
        TRANSLUCENT_SPLIT_BUILDS.set(0);
        TRANSLUCENT_INPUT_QUADS.set(0);
        TRANSLUCENT_MESH_QUADS.set(0);
        TRANSLUCENT_INDEX_QUADS.set(0);
        TRANSLUCENT_MESH_UPLOADS.set(0);
        TRANSLUCENT_BUILD_MISMATCHES.set(0);
        FAILURES.set(0);
        LAST_FAILURE.set("");
    }

    public static void recordRoutedQuad() {
        ROUTED_QUADS.incrementAndGet();
    }

    public static void recordLazyBuilder() {
        LAZY_BUILDERS.incrementAndGet();
    }

    public static void recordStaleOutput() {
        STALE_OUTPUTS.incrementAndGet();
    }

    public static void recordRebuildRequest() {
        REBUILD_REQUESTS.incrementAndGet();
    }

    public static void recordFluidModelValidation() {
        FLUID_MODEL_VALIDATIONS.incrementAndGet();
    }

    public static void recordCanonicalTranslucentPassthrough() {
        CANONICAL_TRANSLUCENT_PASSTHROUGHS.incrementAndGet();
    }

    public static void recordTranslucentBuildAudit(int inputQuads, int meshQuads, int indexQuads) {
        recordTranslucentBuildAudit(inputQuads, meshQuads, indexQuads, false);
    }

    public static void recordTranslucentBuildAudit(
            int inputQuads, int meshQuads, int indexQuads, boolean meshesWereModified
    ) {
        TRANSLUCENT_BUILD_AUDITS.incrementAndGet();
        if (meshesWereModified && meshQuads > inputQuads) {
            TRANSLUCENT_SPLIT_BUILDS.incrementAndGet();
        }
        TRANSLUCENT_INPUT_QUADS.addAndGet(inputQuads);
        TRANSLUCENT_MESH_QUADS.addAndGet(meshQuads);
        TRANSLUCENT_INDEX_QUADS.addAndGet(indexQuads);
    }

    public static void recordUnsortedTranslucentBuildAudit(int meshQuads) {
        TRANSLUCENT_BUILD_AUDITS.incrementAndGet();
        TRANSLUCENT_MESH_QUADS.addAndGet(meshQuads);
    }

    public static long translucentSplitBuildCount() {
        return TRANSLUCENT_SPLIT_BUILDS.get();
    }

    public static void recordTranslucentMeshUpload() {
        TRANSLUCENT_MESH_UPLOADS.incrementAndGet();
    }

    public static void recordTranslucentBuildMismatch(String detail) {
        TRANSLUCENT_BUILD_MISMATCHES.incrementAndGet();
        recordFailure("canonical translucent build invariant", new IllegalStateException(detail));
    }

    public static void recordFailure(String context, Throwable failure) {
        FAILURES.incrementAndGet();
        LAST_FAILURE.set(context + ": " + failure.getClass().getSimpleName() + ": " + failure.getMessage());
    }

    public static long failureCount() {
        return FAILURES.get();
    }

    public static String lastFailure() {
        return LAST_FAILURE.get();
    }

    public static Snapshot snapshot() {
        SodiumPagePassRegistry registry = SodiumCompatBootstrap.currentRegistry();
        SodiumRebuildCoordinator.Snapshot activation = SodiumCompatBootstrap.activationSnapshot();
        return new Snapshot(
            registered,
            registry.generation(),
            registry.pageCount(),
            ROUTED_QUADS.get(),
            LAZY_BUILDERS.get(),
            STALE_OUTPUTS.get(),
            REBUILD_REQUESTS.get(),
            FLUID_MODEL_VALIDATIONS.get(),
            CANONICAL_TRANSLUCENT_PASSTHROUGHS.get(),
            TRANSLUCENT_BUILD_AUDITS.get(),
            TRANSLUCENT_INPUT_QUADS.get(),
            TRANSLUCENT_MESH_QUADS.get(),
            TRANSLUCENT_INDEX_QUADS.get(),
            TRANSLUCENT_MESH_UPLOADS.get(),
            TRANSLUCENT_BUILD_MISMATCHES.get(),
            FAILURES.get(),
            LAST_FAILURE.get(),
            activation.status().name(),
            activation.stagedGeneration(),
            activation.pendingGeneration(),
            activation.executingGeneration(),
            activation.activeGeneration(),
            activation.lastFailure()
        );
    }

    public record Snapshot(
        boolean registered,
        long generation,
        int pageCount,
        long routedQuads,
        long lazyBuilders,
        long staleOutputs,
        long rebuildRequests,
        long fluidModelValidations,
        long canonicalTranslucentPassthroughs,
        long translucentBuildAudits,
        long translucentInputQuads,
        long translucentMeshQuads,
        long translucentIndexQuads,
        long translucentMeshUploads,
        long translucentBuildMismatches,
        long failures,
        String lastFailure,
        String activationStatus,
        long stagedGeneration,
        long pendingGeneration,
        long executingGeneration,
        long activeGeneration,
        String activationFailure
    ) {
    }
}
