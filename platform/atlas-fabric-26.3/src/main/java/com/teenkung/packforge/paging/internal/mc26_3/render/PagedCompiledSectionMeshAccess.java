package com.teenkung.packforge.paging.internal.mc26_3.render;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import java.util.List;

public interface PagedCompiledSectionMeshAccess {

    List<PageDrawRange> resourcepackunbounded$getPageRanges(ChunkSectionLayer layer);

    long resourcepackunbounded$getAtlasGeneration();
}
