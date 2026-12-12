package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.atlas;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasCandidate;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Unit;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(ReloadableResourceManager.class)
abstract class MinecraftReloadBudgetMixin {
    @Shadow @Final private PackType type;
    @Shadow private CloseableResourceManager resources;
    @Unique private AtlasCandidate.Selection packforge$activeSelection;

    @WrapOperation(method = "createReload", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/CloseableResourceManager;close()V"))
    private void packforge$deferClose(CloseableResourceManager active, Operation<Void> original) {
        if (type != PackType.CLIENT_RESOURCES || packforge$activeSelection == null) original.call(active);
    }

    @WrapOperation(method = "createReload", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/server/packs/resources/ReloadableResourceManager;resources:Lnet/minecraft/server/packs/resources/CloseableResourceManager;"))
    private void packforge$stage(ReloadableResourceManager owner, CloseableResourceManager next, Operation<Void> original,
                                 @Share("candidate") LocalRef<CloseableResourceManager> staged) {
        if (type == PackType.CLIENT_RESOURCES && packforge$activeSelection != null) staged.set(next);
        else original.call(owner, next);
    }

    @WrapOperation(method = "createReload", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/SimpleReloadInstance;create(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;Ljava/util/concurrent/CompletableFuture;Z)Lnet/minecraft/server/packs/resources/ReloadInstance;"))
    private ReloadInstance packforge$prepare(ResourceManager current, List<PreparableReloadListener> listeners,
            Executor prepare, Executor apply, CompletableFuture<Unit> initial, boolean profiling,
            Operation<ReloadInstance> original, @Share("candidate") LocalRef<CloseableResourceManager> staged) {
        CloseableResourceManager next = staged.get();
        if (next == null) {
            ReloadInstance reload = original.call(current, listeners, prepare, apply, initial, profiling);
            if (type == PackType.CLIENT_RESOURCES && com.teenkung.packforge.client.config.AtlasPagingAvailability.active()) {
                packforge$activeSelection = AtlasCandidate.Selection.capture();
            }
            return reload;
        }
        CloseableResourceManager active = resources;
        AtlasCandidate candidate = new AtlasCandidate(next, packforge$activeSelection, () -> {
            if (resources != active) throw new IllegalStateException("Overlapping resource manager swap");
            resources = next;
            packforge$activeSelection = AtlasCandidate.Selection.capture();
            active.close();
        });
        var ordered = new ArrayList<>(listeners);
        ordered.addFirst(candidate);
        try {
            return candidate.track(original.call(next, ordered, candidate.counted(prepare), apply, initial, profiling), apply);
        } catch (RuntimeException | Error failure) {
            next.close();
            throw failure;
        }
    }
}
