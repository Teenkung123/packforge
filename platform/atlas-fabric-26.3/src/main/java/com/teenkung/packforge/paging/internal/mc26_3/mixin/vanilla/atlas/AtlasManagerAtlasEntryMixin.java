package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.atlas;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadCoordinator;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AtlasEntry is one level above SpriteLoader and remains in the vanilla reload
 * chain when companion mods wrap or replace SpriteLoader.loadAndStitch.
 */
@Mixin(targets = "net.minecraft.client.resources.model.sprite.AtlasManager$AtlasEntry")
abstract class AtlasManagerAtlasEntryMixin {

    @Shadow @Final private TextureAtlas atlas;
    @Shadow @Final private AtlasManager.AtlasConfig config;

    @Inject(method = "scheduleLoad", at = @At("HEAD"), cancellable = true)
    private void resourcepackunbounded$loadPagedAtlas(
            ResourceManager resources,
            Executor executor,
            int requestedMipLevel,
            CallbackInfoReturnable<CompletableFuture<SpriteLoader.Preparations>> callback
    ) {
        RuntimeHookAudit.record("atlasEntryScheduleLoad");
        ResourcePackUnboundedReloadCoordinator.instance()
                .interceptAtlasEntryLoad(atlas, config, resources, executor, requestedMipLevel)
                .ifPresent(callback::setReturnValue);
    }
}
