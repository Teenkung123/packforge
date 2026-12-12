package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.jspecify.annotations.Nullable;

public interface PagedChunkSectionsAccess {

    void resourcepackunbounded$setPagedData(PagedChunkRenderData data);

    @Nullable PagedChunkRenderData resourcepackunbounded$getPagedData();

    void resourcepackunbounded$invokeVanillaRenderLayers(
            ChunkSectionLayer[] layers,
            GpuSampler sampler,
            RenderPass renderPass,
            GpuTextureView atlas,
            GpuTextureView lightmap,
            @Nullable RenderPipeline renderPipelineOverride,
            @Nullable RenderPipeline renderPipelineOverrideMultidraw
    );
}
