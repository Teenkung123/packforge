package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SimpleModelWrapper.class)
abstract class SimpleModelWrapperMixin {

    @WrapOperation(
            method = "findNonBlockSprites",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;atlasLocation()Lnet/minecraft/resources/Identifier;"
            )
    )
    private static Identifier resourcepackunbounded$logicalAtlasForBlockValidation(
            TextureAtlasSprite sprite,
            Operation<Identifier> original
    ) {
        RuntimeHookAudit.record("simpleModelValidationShim");
        return AtlasSpriteIdentity.isFamily(sprite, AtlasFamilyRegistry.BLOCKS)
                ? AtlasFamilyRegistry.BLOCKS.canonicalTextureId()
                : original.call(sprite);
    }
}
