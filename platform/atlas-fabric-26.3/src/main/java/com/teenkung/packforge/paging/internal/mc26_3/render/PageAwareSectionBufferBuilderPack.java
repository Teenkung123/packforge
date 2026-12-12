package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

public interface PageAwareSectionBufferBuilderPack {

    ByteBufferBuilder resourcepackunbounded$getBuffer(ChunkSectionLayer layer, int pageIndex);
}
