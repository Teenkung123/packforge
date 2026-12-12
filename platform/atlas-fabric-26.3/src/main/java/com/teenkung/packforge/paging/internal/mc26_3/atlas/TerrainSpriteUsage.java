package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.SpriteContents;

import java.util.List;
import java.util.Set;

/** Immutable, bounded semantic result for one terrain sprite in one reload. */
public record TerrainSpriteUsage(
        Identifier spriteId,
        boolean requiresCanonicalTranslucentPage,
        boolean fluid,
        boolean forceTranslucent,
        boolean wholeSpriteConservative,
        boolean unknownCustomGeometry,
        long referencedFaceCount,
        Set<String> modelExamples,
        Set<TerrainUsageReason> reasons,
        List<TerrainUvRegion> sampledRegions
) {
    public TerrainSpriteUsage {
        modelExamples = Set.copyOf(modelExamples);
        reasons = Set.copyOf(reasons);
        sampledRegions = List.copyOf(sampledRegions);
    }

    public static TerrainSpriteUsage fluid(Identifier spriteId) {
        return new TerrainSpriteUsage(spriteId, true, true, false, false, false,
                0L, Set.of(), Set.of(TerrainUsageReason.FLUID), List.of());
    }

    public boolean requiresCanonicalTranslucentPage(SpriteContents contents) {
        if (requiresCanonicalTranslucentPage || fluid || forceTranslucent
                || wholeSpriteConservative || unknownCustomGeometry) {
            return true;
        }
        for (TerrainUvRegion region : sampledRegions) {
            if (contents.computeTransparency(
                    region.minU(), region.minV(), region.maxU(), region.maxV()
            ).hasTranslucent()) {
                return true;
            }
        }
        return false;
    }
}
