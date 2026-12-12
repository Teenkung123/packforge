package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.atlas;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadCoordinator;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureAtlas.class)
abstract class TextureAtlasMixin {

    @WrapMethod(method = "upload")
    private void resourcepackunbounded$uploadPaged(
            SpriteLoader.Preparations preparations,
            Operation<Void> original
    ) {
        RuntimeHookAudit.record("textureAtlasUpload");
        ResourcePackUnboundedReloadCoordinator.instance().upload(
                (TextureAtlas) (Object) this,
                preparations,
                value -> original.call(value)
        );
    }

    @Inject(method = "getSprite", at = @At("HEAD"), cancellable = true)
    private void resourcepackunbounded$lookupLogicalSprite(
            Identifier spriteId,
            CallbackInfoReturnable<TextureAtlasSprite> callback
    ) {
        RuntimeHookAudit.record("textureAtlasLogicalLookup");
        TextureAtlas self = (TextureAtlas) (Object) this;
        TextureAtlasSprite sprite = AtlasPageRegistry.instance().logicalLookup(self.location(), spriteId);
        if (sprite != null) {
            callback.setReturnValue(sprite);
        }
    }
}
