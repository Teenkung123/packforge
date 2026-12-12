package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasGenerationRetirement;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadCoordinator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Isolated entry point loaded only after the Fabric compatibility gate has
 * confirmed that Sodium owns terrain rendering.
 */
public final class SodiumCompatBootstrap {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean();
    private static final AtomicReference<SodiumPagePassRegistry> REGISTRY = new AtomicReference<>(
        SodiumPagePassRegistry.create(0, List.of(AtlasFamilyRegistry.BLOCKS.canonicalTextureId()))
    );
    private static final SodiumRebuildCoordinator REBUILD_COORDINATOR = new SodiumRebuildCoordinator();
    private static final AtomicReference<SodiumPagePassRegistry> PREVIOUS_REGISTRY =
        new AtomicReference<>();

    private SodiumCompatBootstrap() {
    }

    public static void register(EarlyCompatibilitySnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (!snapshot.activationPlan().sodium()) {
            throw new IllegalStateException("Sodium bootstrap invoked while its compatibility gate is disabled");
        }
        if (!snapshot.modVersions().containsKey("sodium")) {
            throw new IllegalStateException("Sodium bootstrap invoked without Sodium in the early mod snapshot");
        }
        if (REGISTERED.compareAndSet(false, true)) {
            SodiumCompatDiagnostics.recordRegistered();
        }
    }

    public static SodiumPagePassRegistry currentRegistry() {
        return REGISTRY.get();
    }

    /** Stages a complete physical block-page set without making it renderable. */
    public static void stagePages(long generation, List<Identifier> textureIds) {
        SodiumPagePassRegistry previous = REGISTRY.get();
        if (generation <= previous.generation()) {
            throw new IllegalArgumentException(
                "Sodium page generation must increase: current=" + previous.generation() + ", new=" + generation
            );
        }

        SodiumPagePassRegistry next = SodiumPagePassRegistry.create(generation, List.copyOf(textureIds))
            .withRetiredPassesFrom(previous);
        PREVIOUS_REGISTRY.set(previous);
        REBUILD_COORDINATOR.stage(generation, next);
    }

    /**
     * Publishes a previously staged page set and requests a reload. The request
     * is deliberately consumed later from SodiumWorldRenderer.setupTerrain.
     */
    public static void requestActivation(long generation) {
        SodiumPagePassRegistry next = REBUILD_COORDINATOR.requestActivation(generation);
        SodiumPagePassRegistry previous = REGISTRY.get();
        if (generation <= previous.generation()) {
            SodiumCompatDiagnostics.recordStaleOutput();
            return;
        }
        if (!REGISTRY.compareAndSet(previous, next)) {
            throw new IllegalStateException("Concurrent Sodium page registry activation");
        }
        SodiumCompatDiagnostics.beginGeneration(generation);
        previous.materialCache().clear();
        if (Minecraft.getInstance().level == null
            && REBUILD_COORDINATOR.activateWithoutWorld(generation)) {
            completeActivation(generation);
        }
    }

    /** Compatibility bridge for the existing adapter callback. */
    public static void commitPages(long generation, List<Identifier> textureIds) {
        stagePages(generation, textureIds);
        requestActivation(generation);
    }

    public static void disablePaging(long generation) {
        commitPages(generation, List.of(AtlasFamilyRegistry.BLOCKS.canonicalTextureId()));
    }

    public static void requestFullTerrainRebuild(long generation) {
        SodiumPagePassRegistry committed = REGISTRY.get();
        if (committed.generation() != generation) {
            SodiumCompatDiagnostics.recordStaleOutput();
        }
        // Activation is consumed by the setupTerrain mixin. This method is
        // retained for the TerrainBackendAdapter contract and never schedules
        // work onto Minecraft's executor.
    }

    public static boolean beginManagedReload() {
        return REBUILD_COORDINATOR.beginManagedReload(REGISTRY.get().generation());
    }

    public static void onManagedReloadHead() {
        REBUILD_COORDINATOR.onReloadHead();
    }

    public static void onManagedReloadReturn() {
        long generation = REGISTRY.get().generation();
        if (REBUILD_COORDINATOR.onReloadReturn(generation)) {
            completeActivation(generation);
        }
    }

    public static void onManagedReloadFailure(RuntimeException failure) {
        long generation = REGISTRY.get().generation();
        REBUILD_COORDINATOR.onReloadFailure(generation, failure);
        ResourcePackUnboundedReloadCoordinator.instance()
            .backendActivationFailed(generation, failure);
    }

    public static SodiumRebuildCoordinator.Snapshot activationSnapshot() {
        return REBUILD_COORDINATOR.snapshot();
    }

    public static void rollbackActivation(long generation, Throwable failure) {
        REBUILD_COORDINATOR.rollback(generation, failure);
        SodiumPagePassRegistry previous = PREVIOUS_REGISTRY.getAndSet(null);
        if (previous != null) {
            REGISTRY.set(previous);
        }
    }

    private static void completeActivation(long generation) {
        SodiumPagePassRegistry active = REGISTRY.get();
        REGISTRY.compareAndSet(active, active.withoutRetiredPasses());
        PREVIOUS_REGISTRY.set(null);
        AtlasGenerationRetirement.acknowledge(generation);
        ResourcePackUnboundedReloadCoordinator.instance()
            .backendActivationAcknowledged(generation);
    }
}
