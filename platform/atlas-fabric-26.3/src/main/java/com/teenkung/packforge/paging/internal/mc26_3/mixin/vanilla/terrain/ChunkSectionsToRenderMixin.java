package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.terrain;

import com.teenkung.packforge.paging.internal.mc26_3.render.PagedChunkGroupRenderer;
import com.teenkung.packforge.paging.internal.mc26_3.render.PagedChunkRenderData;
import com.teenkung.packforge.paging.internal.mc26_3.render.PagedChunkSectionsAccess;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.class)
abstract class ChunkSectionsToRenderMixin implements PagedChunkSectionsAccess {

    @Unique
    private @Nullable PagedChunkRenderData resourcepackunbounded$pagedData;

    @Shadow
    private void renderLayers(
            ChunkSectionLayer[] layers,
            GpuSampler sampler,
            RenderPass renderPass,
            GpuTextureView atlas,
            GpuTextureView lightmap,
            @Nullable RenderPipeline renderPipelineOverride,
            @Nullable RenderPipeline renderPipelineOverrideMultidraw
    ) {
        throw new AssertionError();
    }

    @Override
    public void resourcepackunbounded$setPagedData(PagedChunkRenderData data) {
        resourcepackunbounded$pagedData = data;
    }

    @Override
    public @Nullable PagedChunkRenderData resourcepackunbounded$getPagedData() {
        return resourcepackunbounded$pagedData;
    }

    @Override
    public void resourcepackunbounded$invokeVanillaRenderLayers(
            ChunkSectionLayer[] layers,
            GpuSampler sampler,
            RenderPass renderPass,
            GpuTextureView atlas,
            GpuTextureView lightmap,
            @Nullable RenderPipeline renderPipelineOverride,
            @Nullable RenderPipeline renderPipelineOverrideMultidraw
    ) {
        renderLayers(
                layers,
                sampler,
                renderPass,
                atlas,
                lightmap,
                renderPipelineOverride,
                renderPipelineOverrideMultidraw
        );
    }

    @Inject(method = "renderLayers", at = @At("HEAD"), cancellable = true)
    private void resourcepackunbounded$renderPagedLayers(
            ChunkSectionLayer[] layers,
            GpuSampler sampler,
            RenderPass renderPass,
            GpuTextureView atlas,
            GpuTextureView lightmap,
            @Nullable RenderPipeline renderPipelineOverride,
            @Nullable RenderPipeline renderPipelineOverrideMultidraw,
            CallbackInfo callback
    ) {
        if (resourcepackunbounded$pagedData == null) {
            return;
        }
        new PagedChunkGroupRenderer().renderLayers(
                resourcepackunbounded$pagedData,
                layers,
                sampler,
                renderPass,
                lightmap,
                renderPipelineOverride,
                renderPipelineOverrideMultidraw
        );
        callback.cancel();
    }
}
