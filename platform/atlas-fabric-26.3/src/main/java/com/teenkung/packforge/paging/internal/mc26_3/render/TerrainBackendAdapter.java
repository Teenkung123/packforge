package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.CompatibilityManifest;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.ModCompatibilityState;

public interface TerrainBackendAdapter {

    String id();

    TerrainBackendCapabilities capabilities();

    AtlasPagingCapabilities pagingCapabilities();

    BackendProbeResult probe(ModCompatibilityState mods, CompatibilityManifest manifest);

    void onAtlasSnapshotCommitted(AtlasPageSnapshot blocksSnapshot);

    void requestFullTerrainRebuild(long generation);

    TerrainBackendDiagnostics diagnostics();
}
