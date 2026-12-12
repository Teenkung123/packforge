package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.atlas;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadCoordinator;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(AtlasManager.class)
abstract class AtlasManagerMixin {

    @Inject(method = "prepareSharedState", at = @At("TAIL"))
    private void resourcepackunbounded$createReloadContext(
            PreparableReloadListener.SharedState currentReload,
            CallbackInfo callback
    ) {
        RuntimeHookAudit.record("atlasManagerPrepareSharedState");
        ResourcePackUnboundedReloadCoordinator.instance().prepareSharedState(currentReload);
    }

    @Inject(method = "reload", at = @At("RETURN"), cancellable = true)
    private void resourcepackunbounded$finishReloadContext(
            PreparableReloadListener.SharedState currentReload,
            Executor taskExecutor,
            PreparableReloadListener.PreparationBarrier preparationBarrier,
            Executor reloadExecutor,
            CallbackInfoReturnable<CompletableFuture<Void>> callback
    ) {
        RuntimeHookAudit.record("atlasManagerReloadReturn");
        ResourcePackUnboundedReloadCoordinator.instance().closeInterceptionWindow(currentReload.resourceManager());
        callback.setReturnValue(ResourcePackUnboundedReloadCoordinator.instance().finishReload(
                currentReload.resourceManager(),
                callback.getReturnValue()
        ));
    }
}
