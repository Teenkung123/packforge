package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.render.CurrentGenerationSpriteResolver;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SingleQuadParticle.class)
abstract class SingleQuadParticleMixin {

    @Shadow
    protected TextureAtlasSprite sprite;

    @Inject(
            method = "extract(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;"
                    + "Lnet/minecraft/client/Camera;F)V",
            at = @At("HEAD")
    )
    private void resourcepackunbounded$refreshStalePagedSprite(
            QuadParticleRenderState renderState,
            Camera camera,
            float partialTick,
            CallbackInfo callback
    ) {
        sprite = CurrentGenerationSpriteResolver.resolve(sprite);
    }
}
