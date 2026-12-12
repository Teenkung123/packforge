package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.terrain;

import com.teenkung.packforge.paging.internal.mc26_3.render.PageAwareSectionBufferBuilderPack;
import com.teenkung.packforge.paging.internal.mc26_3.render.PageLayerKey;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashMap;
import java.util.Map;

@Mixin(SectionBufferBuilderPack.class)
abstract class SectionBufferBuilderPackMixin implements PageAwareSectionBufferBuilderPack {

    @Unique
    private final Map<PageLayerKey, ByteBufferBuilder> resourcepackunbounded$extraBuffers =
            new LinkedHashMap<>();

    @Override
    public ByteBufferBuilder resourcepackunbounded$getBuffer(ChunkSectionLayer layer, int pageIndex) {
        if (pageIndex == 0) {
            return ((SectionBufferBuilderPack) (Object) this).buffer(layer);
        }
        return resourcepackunbounded$extraBuffers.computeIfAbsent(
                new PageLayerKey(layer, pageIndex),
                ignored -> new ByteBufferBuilder(64 * 1024)
        );
    }

    @Inject(method = "clearAll", at = @At("TAIL"))
    private void resourcepackunbounded$clearExtraBuffers(CallbackInfo callback) {
        resourcepackunbounded$extraBuffers.values().forEach(ByteBufferBuilder::clear);
    }

    @Inject(method = "discardAll", at = @At("TAIL"))
    private void resourcepackunbounded$discardExtraBuffers(CallbackInfo callback) {
        resourcepackunbounded$extraBuffers.values().forEach(ByteBufferBuilder::discard);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void resourcepackunbounded$closeExtraBuffers(CallbackInfo callback) {
        resourcepackunbounded$extraBuffers.values().forEach(ByteBufferBuilder::close);
        resourcepackunbounded$extraBuffers.clear();
    }
}
