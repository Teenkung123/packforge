package com.teenkung.packforge.paging.internal.mc26_3.render;

public record TerrainBackendCapabilities(
        boolean supportsPagedOpaqueTerrain,
        TranslucentTerrainStrategy translucentTerrainStrategy,
        boolean generationGuarded
) {
    public TerrainBackendCapabilities {
        java.util.Objects.requireNonNull(translucentTerrainStrategy, "translucentTerrainStrategy");
    }
}
