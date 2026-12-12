package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.render.AtlasFamilyRenderTypes;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SingleQuadParticle.Layer.class)
abstract class SingleQuadParticleLayerMixin {

    @Inject(method = "bySprite", at = @At("HEAD"), cancellable = true)
    private static void resourcepackunbounded$physicalParticleLayer(
            TextureAtlasSprite sprite,
            CallbackInfoReturnable<SingleQuadParticle.Layer> callback
    ) {
        SingleQuadParticle.Layer layer = AtlasFamilyRenderTypes.extraPageParticleLayer(sprite);
        if (layer != null) {
            callback.setReturnValue(layer);
        }
    }
}
