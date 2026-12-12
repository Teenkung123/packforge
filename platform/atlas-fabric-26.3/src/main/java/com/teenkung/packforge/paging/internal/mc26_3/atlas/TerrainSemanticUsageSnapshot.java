package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.SpriteContents;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Immutable semantic input consumed by atlas planning; never a mutable latest-bake cache. */
public record TerrainSemanticUsageSnapshot(Map<Identifier, TerrainSpriteUsage> usages) {
    private static final Set<Identifier> BOOTSTRAP_FLUIDS = Set.of(
            Identifier.withDefaultNamespace("block/water_still"),
            Identifier.withDefaultNamespace("block/water_flow"),
            Identifier.withDefaultNamespace("block/water_overlay"),
            Identifier.withDefaultNamespace("block/lava_still"),
            Identifier.withDefaultNamespace("block/lava_flow")
    );

    public TerrainSemanticUsageSnapshot {
        usages = Map.copyOf(usages);
    }

    public static TerrainSemanticUsageSnapshot bootstrap() {
        Map<Identifier, TerrainSpriteUsage> values = new LinkedHashMap<>();
        BOOTSTRAP_FLUIDS.forEach(id -> values.put(id, TerrainSpriteUsage.fluid(id)));
        return new TerrainSemanticUsageSnapshot(values);
    }

    public TerrainSpriteUsage usage(Identifier spriteId) {
        return usages.get(spriteId);
    }

    public boolean requiresCanonicalTranslucentPage(Identifier spriteId) {
        TerrainSpriteUsage usage = usages.get(spriteId);
        return usage != null && usage.requiresCanonicalTranslucentPage();
    }

    public boolean requiresCanonicalTranslucentPage(Identifier spriteId, SpriteContents contents) {
        TerrainSpriteUsage usage = usages.get(spriteId);
        return usage != null && usage.requiresCanonicalTranslucentPage(contents);
    }
}
