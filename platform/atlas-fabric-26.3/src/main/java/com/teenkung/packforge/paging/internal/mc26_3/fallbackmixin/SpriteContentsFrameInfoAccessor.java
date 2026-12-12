package com.teenkung.packforge.paging.internal.mc26_3.fallbackmixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$FrameInfo")
public interface SpriteContentsFrameInfoAccessor {

    @Accessor("index")
    int resourcepackunbounded$getIndex();

    @Accessor("time")
    int resourcepackunbounded$getTime();
}
