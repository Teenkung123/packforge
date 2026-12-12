package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import java.util.Set;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

public interface SodiumChunkBufferBridge {

    SodiumPagePassRegistry resourcepackunbounded$registry();

    Set<TerrainRenderPass> resourcepackunbounded$usedPasses();

    static Material pageMaterial(
        ChunkBuildBuffers buffers,
        Material canonical,
        TextureAtlasSprite sprite
    ) {
        int pageIndex = pageIndex(buffers, sprite);
        SodiumPagePassRegistry registry = ((SodiumChunkBufferBridge) buffers).resourcepackunbounded$registry();
        Material material = registry.materialCache().pageMaterial(canonical, pageIndex);
        if (pageIndex > 0) {
            SodiumCompatDiagnostics.recordRoutedQuad();
        }
        return material;
    }

    public static int pageIndex(ChunkBuildBuffers buffers, TextureAtlasSprite sprite) {
        SodiumPagePassRegistry registry = ((SodiumChunkBufferBridge) buffers).resourcepackunbounded$registry();
        return sprite == null ? 0 : registry.pageIndex(sprite.atlasLocation());
    }

    static TerrainRenderPass[] passesForFinish(ChunkBuildBuffers buffers) {
        SodiumChunkBufferBridge bridge = (SodiumChunkBufferBridge) buffers;
        return bridge.resourcepackunbounded$registry()
            .usedPassesInFinishOrder(bridge.resourcepackunbounded$usedPasses());
    }
}
