package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import java.util.Set;

/** Fluid-specific facade over the generation-scoped terrain route audit. */
public final class FluidRouteAudit {
    private final TerrainRouteAudit terrainAudit;

    private FluidRouteAudit(TerrainRouteAudit terrainAudit) {
        this.terrainAudit = terrainAudit;
    }

    public static FluidRouteAudit disabled(long generation) {
        return new FluidRouteAudit(TerrainRouteAudit.disabled(generation));
    }

    public static FluidRouteAudit tracing(long generation, Set<String> tracedSprites, int maximumEvents) {
        return new FluidRouteAudit(TerrainRouteAudit.tracing(generation, tracedSprites, maximumEvents));
    }

    public void record(TerrainRouteAudit.RouteStage stage, String spriteId, int pageIndex,
                       String physicalTextureId, String semanticPass, String detail) {
        terrainAudit.record(stage, spriteId, pageIndex, physicalTextureId, semanticPass, detail);
    }

    public TerrainRouteAudit.Snapshot snapshot() {
        return terrainAudit.snapshot();
    }
}
