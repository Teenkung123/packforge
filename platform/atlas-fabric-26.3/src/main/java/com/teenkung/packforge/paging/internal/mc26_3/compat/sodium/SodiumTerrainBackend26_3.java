package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.PhysicalAtlasPage;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.CompatibilityManifest;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.ModCompatibilityState;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.OptionalRendererCapabilities;
import com.teenkung.packforge.paging.internal.mc26_3.render.BackendProbeResult;
import com.teenkung.packforge.paging.internal.mc26_3.render.AtlasPagingCapabilities;
import com.teenkung.packforge.paging.internal.mc26_3.render.TerrainBackendAdapter;
import com.teenkung.packforge.paging.internal.mc26_3.render.TerrainBackendCapabilities;
import com.teenkung.packforge.paging.internal.mc26_3.render.TerrainBackendDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.render.TranslucentTerrainStrategy;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * Version-pinned facade used by the loader-neutral atlas coordinator.
 */
public final class SodiumTerrainBackend26_3 implements TerrainBackendAdapter {

    @Override
    public String id() {
        return "sodium";
    }

    @Override
    public TerrainBackendCapabilities capabilities() {
        return new TerrainBackendCapabilities(
                true,
                TranslucentTerrainStrategy.SINGLE_CANONICAL_PAGE,
                true
        );
    }

    @Override
    public AtlasPagingCapabilities pagingCapabilities() {
        return AtlasPagingCapabilities.dynamic(true, false);
    }

    @Override
    public BackendProbeResult probe(ModCompatibilityState mods, CompatibilityManifest manifest) {
        if (!mods.loaded("sodium")) {
            return BackendProbeResult.unsupported("Sodium is not loaded");
        }
        if (mods.loaded("iris")) {
            return BackendProbeResult.unsupported("Iris is loaded; select the Iris/Sodium semantic bridge");
        }
        BackendProbeResult layout = OptionalRendererCapabilities.runtime().sodium(mods);
        if (!layout.supported()) {
            return layout;
        }
        return BackendProbeResult.supported("Detected Sodium page-pass backend: " + layout.detail());
    }

    @Override
    public void onAtlasSnapshotCommitted(AtlasPageSnapshot blocksSnapshot) {
        if (!blocksSnapshot.family().equals(AtlasFamilyRegistry.BLOCKS)) {
            throw new IllegalArgumentException("Sodium terrain backend only accepts the blocks family");
        }
        onAtlasSnapshotCommitted(
            blocksSnapshot.generation(),
            blocksSnapshot.pages().stream().map(PhysicalAtlasPage::textureId).toList()
        );
    }

    public void onAtlasSnapshotCommitted(long generation, List<Identifier> physicalBlockPages) {
        stagePages(generation, physicalBlockPages);
        requestActivation(generation);
    }

    /** Explicit adapter staging hook for the common atlas transaction. */
    public void stagePages(long generation, List<Identifier> physicalBlockPages) {
        SodiumCompatBootstrap.stagePages(generation, physicalBlockPages);
    }

    /** Explicit adapter activation hook after common atlas publication succeeds. */
    public void requestActivation(long generation) {
        SodiumCompatBootstrap.requestActivation(generation);
    }

    @Override
    public void requestFullTerrainRebuild(long generation) {
        SodiumCompatBootstrap.requestFullTerrainRebuild(generation);
    }

    public void disablePaging(long generation) {
        SodiumCompatBootstrap.disablePaging(generation);
        SodiumCompatBootstrap.requestFullTerrainRebuild(generation);
    }

    @Override
    public TerrainBackendDiagnostics diagnostics() {
        SodiumCompatDiagnostics.Snapshot snapshot = SodiumCompatDiagnostics.snapshot();
        return new TerrainBackendDiagnostics(
            id(),
            snapshot.generation(),
            snapshot.pageCount(),
            snapshot.routedQuads(),
            snapshot.staleOutputs(),
            snapshot.rebuildRequests(),
            snapshot.lastFailure()
        );
    }
}
