package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.util.List;
import java.util.Map;

public record CompatibilityManifest(
    int schemaVersion,
    String minecraftVersionLine,
    String targetMinecraftVersion,
    String platform,
    Map<String, List<String>> platformRuntime,
    List<TerrainBackend> terrainBackends,
    Map<String, List<String>> noDirectAdapterSmokeTargets
) {

    public record TerrainBackend(
        String id,
        Map<String, List<String>> requiredMods,
        String validationRequirement
    ) {
    }
}
