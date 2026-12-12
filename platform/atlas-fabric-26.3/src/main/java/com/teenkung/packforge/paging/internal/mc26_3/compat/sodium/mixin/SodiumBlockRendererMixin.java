package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumChunkBufferBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockRenderer.class, remap = false)
public abstract class SodiumBlockRendererMixin {

    @Shadow
    private ChunkBuildBuffers buffers;

    @WrapOperation(
        method = "bufferQuad(Lnet/caffeinemc/mods/sodium/client/render/model/MutableQuadViewImpl;[F"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;"
                + "get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)"
                + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;"
        )
    )
    private ChunkModelBuilder resourcepackunbounded$routeBuilderByPhysicalPage(
        ChunkBuildBuffers buffers,
        TerrainRenderPass ignoredCanonicalPass,
        Operation<ChunkModelBuilder> original,
        @Local TextureAtlasSprite atlasSprite,
        @Local(argsOnly = true) Material canonicalMaterial
    ) {
        int pageIndex = atlasSprite == null ? 0
            : SodiumChunkBufferBridge.pageIndex(buffers, atlasSprite);
        if (canonicalMaterial.pass.isTranslucent() && pageIndex != 0) {
            throw new IllegalStateException(
                "Side-page translucent terrain is forbidden: sprite=" + atlasSprite.contents().name()
                    + ", page=" + pageIndex
            );
        }
        if (pageIndex == 0) {
            return original.call(buffers, canonicalMaterial.pass);
        }
        Material pageMaterial = SodiumChunkBufferBridge.pageMaterial(
            buffers,
            canonicalMaterial,
            atlasSprite
        );
        return original.call(buffers, pageMaterial.pass);
    }
}
