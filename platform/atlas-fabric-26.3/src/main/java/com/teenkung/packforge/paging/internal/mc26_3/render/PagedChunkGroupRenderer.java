package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.jspecify.annotations.Nullable;

public final class PagedChunkGroupRenderer {

    public void renderLayers(
            PagedChunkRenderData data,
            ChunkSectionLayer[] layers,
            GpuSampler sampler,
            RenderPass renderPass,
            GpuTextureView lightmap,
            @Nullable RenderPipeline renderPipelineOverride,
            @Nullable RenderPipeline renderPipelineOverrideMultidraw
    ) {
        if (!data.isCurrentGeneration(VanillaTerrainRuntime.generation())) {
            return;
        }
        for (ChunkSectionLayer layer : layers) {
            ChunkSectionLayer[] singleLayer = {layer};
            for (PagedChunkRenderData.PageRenderer page : data.pages().values()) {
                if (!page.renderedLayers().contains(layer)) {
                    continue;
                }
                ((PagedChunkSectionsAccess) (Object) page.renderer())
                        .resourcepackunbounded$invokeVanillaRenderLayers(
                                singleLayer,
                                sampler,
                                renderPass,
                                page.textureView(),
                                lightmap,
                                renderPipelineOverride,
                                renderPipelineOverrideMultidraw
                        );
            }
        }
    }
}
