package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.render.MovingBlockRenderTypeShim;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.MovingBlockFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MovingBlockFeatureRenderer.class)
abstract class BlockFeatureRendererMixin {

    @WrapOperation(
            method = "putBakedQuad("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "FFF"
                    + "Lnet/minecraft/client/resources/model/geometry/BakedQuad;"
                    + "Lcom/mojang/blaze3d/vertex/QuadInstance;"
                    + "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;"
                    + "I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/feature/MovingBlockFeatureRenderer;getVertexBuilder("
                            + "Lnet/minecraft/client/renderer/rendertype/RenderType;)"
                            + "Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            ),
            require = 2,
            expect = 2,
            allow = 2
    )
    private VertexConsumer resourcepackunbounded$physicalMovingBlockPage(
            MovingBlockFeatureRenderer renderer,
            RenderType vanillaType,
            Operation<VertexConsumer> original,
            @Local(argsOnly = true) BakedQuad quad,
            @Local(argsOnly = true) ChunkSectionLayer layer
    ) {
        RenderType selected = MovingBlockRenderTypeShim.select(quad, layer, vanillaType);
        return original.call(renderer, selected);
    }
}
