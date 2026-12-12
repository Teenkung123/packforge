package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.teenkung.packforge.paging.internal.mc26_3.render.RenderBindingAudit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.feature.FlameFeatureRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.model.sprite.SpriteId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlameFeatureRenderer.class)
abstract class FlameFeatureRendererMixin {

    @WrapOperation(
            method = "buildGroup",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/resources/model/sprite/AtlasManager;get("
                            + "Lnet/minecraft/client/resources/model/sprite/SpriteId;)"
                            + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"
            )
    )
    private TextureAtlasSprite resourcepackunbounded$requireCanonicalFireSprite(
            AtlasManager atlasManager,
            SpriteId spriteId,
            Operation<TextureAtlasSprite> original
    ) {
        TextureAtlasSprite sprite = original.call(atlasManager, spriteId);
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(sprite).orElse(null);
        if (binding != null && binding.family().equals(AtlasFamilyRegistry.BLOCKS)) {
            RuntimeHookAudit.record("flameCanonicalPageSubmit");
            RenderBindingAudit.nonChunkBlock(binding, AtlasFamilyRegistry.BLOCKS.canonicalTextureId());
            if (!binding.isPageZero()) {
                throw new IllegalStateException(
                        "Entity flame sprite must remain on canonical blocks page 0: "
                                + binding.spriteId() + " -> " + binding.physicalTextureId()
                );
            }
        }
        return sprite;
    }
}
