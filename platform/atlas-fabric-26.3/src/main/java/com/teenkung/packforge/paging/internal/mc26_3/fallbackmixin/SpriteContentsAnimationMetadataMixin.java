package com.teenkung.packforge.paging.internal.mc26_3.fallbackmixin;

import com.teenkung.packforge.paging.internal.mc26_3.fallback.SpriteAnimationMetadata;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/** Captures animation metadata that vanilla otherwise resolves and discards. */
@Mixin(SpriteContents.class)
public abstract class SpriteContentsAnimationMetadataMixin implements SpriteAnimationMetadata {

    @Unique
    private int resourcepackunbounded$defaultFrameTime = 1;

    @Inject(
            method = "<init>(Lnet/minecraft/resources/Identifier;"
                    + "Lnet/minecraft/client/resources/metadata/animation/FrameSize;"
                    + "Lcom/mojang/blaze3d/platform/NativeImage;"
                    + "Ljava/util/Optional;Ljava/util/List;Ljava/util/Optional;)V",
            at = @At("RETURN")
    )
    private void resourcepackunbounded$captureAnimationDefaults(
            Identifier name,
            FrameSize frameSize,
            NativeImage image,
            Optional<AnimationMetadataSection> animation,
            List<MetadataSectionType.WithValue<?>> additionalMetadata,
            Optional<TextureMetadataSection> textureMetadata,
            CallbackInfo callback
    ) {
        resourcepackunbounded$defaultFrameTime =
                animation.map(AnimationMetadataSection::defaultFrameTime).orElse(1);
    }

    @Override
    public int resourcepackunbounded$defaultFrameTime() {
        return resourcepackunbounded$defaultFrameTime;
    }
}
