package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.teenkung.packforge.paging.internal.mc26_3.render.ItemMaterialRenderShim;
import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;

@Mixin(BakedQuad.MaterialInfo.class)
abstract class BakedQuadMaterialInfoMixin {

    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void resourcepackunbounded$physicalItemRenderType(
            Material.Baked material,
            Transparency transparency,
            int tintIndex,
            Direction shadeDirectionOverride,
            int lightEmission,
            CallbackInfoReturnable<BakedQuad.MaterialInfo> callback
    ) {
        RuntimeHookAudit.record("bakedQuadMaterialShim");
        boolean managed = AtlasSpriteIdentity.isFamily(material.sprite(), AtlasFamilyRegistry.BLOCKS)
                || AtlasSpriteIdentity.isFamily(material.sprite(), AtlasFamilyRegistry.ITEMS);
        if (managed) {
            callback.setReturnValue(ItemMaterialRenderShim.create(
                    material,
                    transparency,
                    tintIndex,
                    shadeDirectionOverride,
                    lightEmission
            ));
        }
    }
}
