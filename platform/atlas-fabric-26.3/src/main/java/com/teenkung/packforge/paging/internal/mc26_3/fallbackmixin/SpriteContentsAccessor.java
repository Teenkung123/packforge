package com.teenkung.packforge.paging.internal.mc26_3.fallbackmixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {

    @Accessor("originalImage")
    NativeImage resourcepackunbounded$getOriginalImage();

    @Accessor("additionalMetadata")
    List<MetadataSectionType.WithValue<?>> resourcepackunbounded$getAdditionalMetadata();

    @Accessor("mipmapStrategy")
    MipmapStrategy resourcepackunbounded$getMipmapStrategy();

    @Accessor("alphaCutoffBias")
    float resourcepackunbounded$getAlphaCutoffBias();
}
