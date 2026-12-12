package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.terrain;

import com.teenkung.packforge.paging.internal.mc26_3.render.PageDrawRange;
import com.teenkung.packforge.paging.internal.mc26_3.render.PagedSectionResultsAccess;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mixin(SectionCompiler.Results.class)
abstract class SectionCompilerResultsMixin implements PagedSectionResultsAccess {

    @Unique
    private Map<ChunkSectionLayer, List<PageDrawRange>> resourcepackunbounded$pageRanges = Map.of();

    @Unique
    private long resourcepackunbounded$atlasGeneration = -1;

    @Override
    public void resourcepackunbounded$setPageMetadata(
            Map<ChunkSectionLayer, List<PageDrawRange>> ranges,
            long generation
    ) {
        Map<ChunkSectionLayer, List<PageDrawRange>> copy = new EnumMap<>(ChunkSectionLayer.class);
        ranges.forEach((layer, layerRanges) -> copy.put(layer, List.copyOf(layerRanges)));
        resourcepackunbounded$pageRanges = Map.copyOf(copy);
        resourcepackunbounded$atlasGeneration = generation;
    }

    @Override
    public Map<ChunkSectionLayer, List<PageDrawRange>> resourcepackunbounded$getPageRanges() {
        return resourcepackunbounded$pageRanges;
    }

    @Override
    public long resourcepackunbounded$getAtlasGeneration() {
        return resourcepackunbounded$atlasGeneration;
    }
}
