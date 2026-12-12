package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;

public record PagedChunkRenderData(
        long generation,
        Map<Integer, PageRenderer> pages
) {
    public PagedChunkRenderData {
        pages = Collections.unmodifiableMap(new LinkedHashMap<>(pages));
    }

    public boolean isCurrentGeneration(long currentGeneration) {
        return generation == currentGeneration;
    }

    public record PageRenderer(
            GpuTextureView textureView,
            ChunkSectionsToRender renderer,
            Set<ChunkSectionLayer> renderedLayers
    ) {
        public PageRenderer {
            renderedLayers = Set.copyOf(renderedLayers);
        }
    }
}
