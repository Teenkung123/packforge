package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasBackendLifecycle;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasGenerationRetirement;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.render.AtlasPagingCapabilities;

import java.util.List;

final class FabricAtlasBackendLifecycle implements AtlasBackendLifecycle {

    private final String backend;
    private boolean stagedTerrain;

    FabricAtlasBackendLifecycle(EarlyCompatibilitySnapshot compatibility) {
        this.backend = compatibility.activationPlan().terrainBackend();
    }

    @Override
    public synchronized void stage(long generation, List<AtlasPageSnapshot> snapshots) {
        AtlasPageSnapshot blocks = snapshots.stream()
                .filter(snapshot -> snapshot.family().equals(AtlasFamilyRegistry.BLOCKS))
                .findFirst()
                .orElse(null);
        if (blocks == null || (!backend.equals("sodium") && !backend.equals("iris_sodium"))) {
            stagedTerrain = false;
            return;
        }
        List<net.minecraft.resources.Identifier> textureIds = blocks.pages().stream()
                .map(page -> page.textureId())
                .toList();
        com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap.stagePages(
                generation,
                textureIds
        );
        if (backend.equals("iris_sodium")) {
            com.teenkung.packforge.paging.internal.mc26_3.compat.iris.IrisCompatDiagnostics
                    .stagePhysicalPages(generation, textureIds.size());
        }
        stagedTerrain = true;
    }

    @Override
    public synchronized void activate(long generation) {
        if (!stagedTerrain) {
            AtlasGenerationRetirement.acknowledge(generation);
            return;
        }
        com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap
                .requestActivation(generation);
        stagedTerrain = false;
    }

    @Override
    public synchronized void rollback(long generation, Throwable failure) {
        if (backend.equals("sodium") || backend.equals("iris_sodium")) {
            com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap
                    .rollbackActivation(generation, failure);
        }
        stagedTerrain = false;
    }

    @Override
    public AtlasPagingCapabilities capabilities() {
        return AtlasPagingCapabilities.dynamic(
                !backend.equals("single_page"),
                backend.equals("iris_sodium")
        );
    }
}
