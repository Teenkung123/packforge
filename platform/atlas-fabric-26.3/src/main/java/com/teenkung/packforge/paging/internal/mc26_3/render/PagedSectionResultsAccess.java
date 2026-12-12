package com.teenkung.packforge.paging.internal.mc26_3.render;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import java.util.List;
import java.util.Map;

public interface PagedSectionResultsAccess {

    void resourcepackunbounded$setPageMetadata(
            Map<ChunkSectionLayer, List<PageDrawRange>> ranges,
            long generation
    );

    Map<ChunkSectionLayer, List<PageDrawRange>> resourcepackunbounded$getPageRanges();

    long resourcepackunbounded$getAtlasGeneration();
}
