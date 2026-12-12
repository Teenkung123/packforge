package com.teenkung.packforge.paging.internal.mc26_3.compat.iris;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumTerrainBackend26_3;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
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
 * Iris is a semantic decorator over the Sodium terrain backend. Physical page
 * atlases remain ordinary TextureAtlas uploads, allowing Iris's own PBR loader
 * and albedo texture notification path to select matching normal/specular
 * holders without a duplicate atlas implementation here.
 */
public final class IrisSodiumTerrainBridge26_3 implements TerrainBackendAdapter {

    private final SodiumTerrainBackend26_3 sodiumBackend;

    public IrisSodiumTerrainBridge26_3(SodiumTerrainBackend26_3 sodiumBackend) {
        this.sodiumBackend = sodiumBackend;
    }

    @Override
    public String id() {
        return "iris_sodium";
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
        return AtlasPagingCapabilities.dynamic(true, true);
    }

    @Override
    public BackendProbeResult probe(ModCompatibilityState mods, CompatibilityManifest manifest) {
        if (!mods.loaded("sodium") || !mods.loaded("iris")) {
            return BackendProbeResult.unsupported("The Iris bridge requires both Iris and Sodium");
        }
        BackendProbeResult layout = OptionalRendererCapabilities.runtime().irisSodium(mods);
        if (!layout.supported()) {
            return layout;
        }
        return BackendProbeResult.supported("Detected Iris/Sodium semantic bridge: " + layout.detail());
    }

    @Override
    public void onAtlasSnapshotCommitted(AtlasPageSnapshot blocksSnapshot) {
        sodiumBackend.stagePages(
            blocksSnapshot.generation(),
            blocksSnapshot.pages().stream().map(page -> page.textureId()).toList()
        );
        IrisCompatDiagnostics.stagePhysicalPages(
            blocksSnapshot.generation(),
            blocksSnapshot.pages().size()
        );
        sodiumBackend.requestActivation(blocksSnapshot.generation());
    }

    public void onAtlasSnapshotCommitted(long generation, List<Identifier> physicalBlockPages) {
        sodiumBackend.stagePages(generation, physicalBlockPages);
        IrisCompatDiagnostics.stagePhysicalPages(generation, physicalBlockPages.size());
        sodiumBackend.requestActivation(generation);
    }

    @Override
    public void requestFullTerrainRebuild(long generation) {
        sodiumBackend.requestFullTerrainRebuild(generation);
    }

    public void disablePaging(long generation) {
        IrisCompatDiagnostics.stagePhysicalPages(generation, 1);
        sodiumBackend.disablePaging(generation);
    }

    @Override
    public TerrainBackendDiagnostics diagnostics() {
        IrisCompatDiagnostics.synchronizeActivation(SodiumCompatBootstrap.activationSnapshot());
        TerrainBackendDiagnostics sodium = sodiumBackend.diagnostics();
        return new TerrainBackendDiagnostics(
            id(),
            sodium.generation(),
            sodium.pageCount(),
            sodium.routedQuads(),
            sodium.staleOutputsRejected(),
            sodium.rebuildRequests(),
            sodium.lastFailure()
        );
    }
}
