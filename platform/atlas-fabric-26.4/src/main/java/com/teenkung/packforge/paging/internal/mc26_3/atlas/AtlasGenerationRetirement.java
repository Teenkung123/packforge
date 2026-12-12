package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;

import java.util.Map;

/**
 * Retains at most the immediately previous physical generation through one
 * subsequent atlas transaction. Renderer acknowledgement proves chunk output
 * has moved forward, but a frame prepared before the commit can still contain
 * the previous generation's texture IDs.
 */
public final class AtlasGenerationRetirement {

    private static PendingRetirement pending;
    private static PendingRetirement retained;

    private AtlasGenerationRetirement() {
    }

    public static synchronized void stage(
            long generation,
            TextureManager textureManager,
            AtlasPageRegistry.AtlasRegistryState previous
    ) {
        if (pending != null) {
            throw new IllegalStateException(
                    "Atlas generation " + pending.generation
                            + " is still awaiting backend acknowledgement"
            );
        }
        releaseRetained();
        if (previous.generation() < 0 || previous.snapshots().isEmpty()) {
            return;
        }
        pending = new PendingRetirement(generation, textureManager, previous.snapshots());
    }

    public static synchronized boolean acknowledge(long generation) {
        if (pending == null) {
            return true;
        }
        if (pending.generation != generation) {
            return false;
        }
        if (retained != null) {
            throw new IllegalStateException(
                    "Atlas generation " + retained.generation
                            + " was not released before acknowledging generation " + generation
            );
        }
        retained = pending;
        pending = null;
        return true;
    }

    /**
     * Cancels retirement staged by a registry transaction that was rolled
     * back. The previous generation remains live, so its textures must not be
     * released here.
     */
    public static synchronized boolean rollback(long generation) {
        if (pending == null || pending.generation != generation) {
            return false;
        }
        pending = null;
        return true;
    }

    public static synchronized long pendingGeneration() {
        return pending == null ? -1 : pending.generation;
    }

    static synchronized long heldBytes() {
        return Math.addExact(bytes(pending), bytes(retained));
    }

    private static long bytes(PendingRetirement generation) {
        if (generation == null) return 0L;
        // The snapshot includes canonical page zero. Counting it is conservative.
        return generation.snapshots.values().stream().mapToLong(AtlasPageSnapshot::estimatedBytes)
                .reduce(0L, Math::addExact);
    }

    public static synchronized void clear() {
        if (pending != null) {
            release(pending);
            pending = null;
        }
        releaseRetained();
    }

    private static void releaseRetained() {
        if (retained == null) {
            return;
        }
        release(retained);
        retained = null;
    }

    private static void release(PendingRetirement retirement) {
        retirement.snapshots.values().forEach(snapshot ->
                snapshot.pages().stream().skip(1)
                        .forEach(page -> release(retirement.textureManager, page))
        );
    }

    private static void release(TextureManager textureManager, PhysicalAtlasPage page) {
        TextureAtlas atlas = page.registeredAtlas();
        // The owning TextureAtlas releases the provider when closed.
        if (atlas != null) {
            atlas.close();
        }
    }

    private record PendingRetirement(
            long generation,
            TextureManager textureManager,
            Map<com.teenkung.packforge.paging.internal.api.AtlasFamilyKey, AtlasPageSnapshot> snapshots
    ) {
        private PendingRetirement {
            snapshots = Map.copyOf(snapshots);
        }
    }
}
