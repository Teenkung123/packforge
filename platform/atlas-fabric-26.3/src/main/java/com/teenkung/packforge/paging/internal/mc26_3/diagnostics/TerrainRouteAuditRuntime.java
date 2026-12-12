package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/** Bounded opt-in route trace shared by planner, upload and renderer hooks. */
public final class TerrainRouteAuditRuntime {
    public static final String PROPERTY = "resourcepackunbounded.debug.traceTerrainSprites";
    private static final AtomicReference<TerrainRouteAudit> CURRENT =
            new AtomicReference<>(TerrainRouteAudit.disabled(0));

    private TerrainRouteAuditRuntime() {
    }

    public static void begin(long generation) {
        String raw = System.getProperty(PROPERTY, "");
        Set<String> sprites = new LinkedHashSet<>();
        Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .limit(64)
                .forEach(sprites::add);
        CURRENT.set(sprites.isEmpty()
                ? TerrainRouteAudit.disabled(generation)
                : TerrainRouteAudit.tracing(generation, sprites, TerrainRouteAudit.DEFAULT_MAX_EVENTS));
    }

    public static TerrainRouteAudit.Snapshot snapshot() {
        return CURRENT.get().snapshot();
    }

    public static void record(
            TerrainRouteAudit.RouteStage stage,
            String spriteId,
            int pageIndex,
            String physicalTextureId,
            String semanticPass,
            String detail
    ) {
        CURRENT.get().record(stage, spriteId, pageIndex, physicalTextureId, semanticPass, detail);
    }

    public static void recordFluidModel(
            TerrainRouteAudit.RouteStage stage,
            FluidModel model,
            String detail
    ) {
        recordMaterial(stage, model.stillMaterial(), detail);
        recordMaterial(stage, model.flowingMaterial(), detail);
        if (model.overlayMaterial() != null) {
            recordMaterial(stage, model.overlayMaterial(), detail);
        }
    }

    private static void recordMaterial(
            TerrainRouteAudit.RouteStage stage,
            Material.Baked material,
            String detail
    ) {
        int page = AtlasPageRegistry.instance().pageIndexOf(material.sprite().atlasLocation());
        record(stage, material.sprite().contents().name().toString(), Math.max(0, page),
                material.sprite().atlasLocation().toString(), modelPass(material), detail);
    }

    private static String modelPass(Material.Baked material) {
        return material.forceTranslucent() ? "translucent-forced" : "fluid-model";
    }
}
