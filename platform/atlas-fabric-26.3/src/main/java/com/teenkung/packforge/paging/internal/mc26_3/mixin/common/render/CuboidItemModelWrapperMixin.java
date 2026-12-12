package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.render.AtlasValidationShims;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(CuboidItemModelWrapper.class)
abstract class CuboidItemModelWrapperMixin {

    @Inject(method = "validateAtlasUsage", at = @At("HEAD"), cancellable = true)
    private static void resourcepackunbounded$validateLogicalFamilies(
            List<BakedQuad> quads,
            CallbackInfo callback
    ) {
        RuntimeHookAudit.record("itemModelValidationShim");
        AtlasValidationShims.validateItemModel(quads);
        callback.cancel();
    }
}
