package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.FluidSpriteDiscoveryCache;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(FluidStateModelSet.class)
abstract class FluidStateModelSetMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void resourcepackunbounded$discoverFluidSprites(
            Map<Fluid, FluidModel> modelByFluid,
            FluidModel missingModel,
            CallbackInfo callbackInfo
    ) {
        FluidSpriteDiscoveryCache.instance().capture(modelByFluid.values(), missingModel);
    }
}
