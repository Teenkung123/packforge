package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.CuboidTerrainSemanticAnalyzer;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.TerrainSemanticUsageAttempt;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.TerrainSemanticUsageCoordinator;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.client.resources.model.ClientItemInfoLoader;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(ModelManager.class)
abstract class ModelManagerTerrainSemanticMixin {

    @Inject(method = "discoverModelDependencies", at = @At("RETURN"))
    private static void resourcepackunbounded$captureBlockTerrainSemantics(
            Map<Identifier, UnbakedModel> unbakedModels,
            BlockStateModelLoader.LoadedModels blockRoots,
            ClientItemInfoLoader.LoadedClientInfos ignoredItemRoots,
            CallbackInfoReturnable<?> callback
    ) {
        TerrainSemanticUsageAttempt attempt =
                TerrainSemanticUsageCoordinator.instance().claimForModelDiscovery();
        if (attempt == null) {
            return;
        }
        try {
            attempt.complete(CuboidTerrainSemanticAnalyzer.analyze(
                    unbakedModels,
                    blockRoots,
                    callback.getReturnValue(),
                    attempt.advisors()
            ));
        } catch (Throwable failure) {
            attempt.fail(failure);
        }
    }
}
