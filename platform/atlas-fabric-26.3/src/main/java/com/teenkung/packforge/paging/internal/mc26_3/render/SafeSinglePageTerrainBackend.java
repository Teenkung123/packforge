package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.CompatibilityManifest;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.ModCompatibilityState;

import java.util.concurrent.atomic.AtomicLong;

public final class SafeSinglePageTerrainBackend implements TerrainBackendAdapter {

    private final AtomicLong generation = new AtomicLong(-1);

    @Override
    public String id() {
        return "safe_single_page";
    }

    @Override
    public TerrainBackendCapabilities capabilities() {
        return new TerrainBackendCapabilities(false, TranslucentTerrainStrategy.SINGLE_CANONICAL_PAGE, true);
    }

    @Override
    public AtlasPagingCapabilities pagingCapabilities() {
        return AtlasPagingCapabilities.dynamic(false, false);
    }

    @Override
    public BackendProbeResult probe(ModCompatibilityState mods, CompatibilityManifest manifest) {
        return BackendProbeResult.supported("Bounded single-page terrain fallback");
    }

    @Override
    public void onAtlasSnapshotCommitted(AtlasPageSnapshot blocksSnapshot) {
        if (blocksSnapshot.pages().size() != 1) {
            throw new IllegalArgumentException("Safe terrain backend cannot accept a multi-page blocks atlas");
        }
        generation.set(blocksSnapshot.generation());
    }

    @Override
    public void requestFullTerrainRebuild(long requestedGeneration) {
        if (requestedGeneration != generation.get()) {
            throw new IllegalStateException("Refusing a stale terrain rebuild request");
        }
    }

    @Override
    public TerrainBackendDiagnostics diagnostics() {
        return new TerrainBackendDiagnostics(id(), generation.get(), 1, 0, 0, 0, "");
    }
}
