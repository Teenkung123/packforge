package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.render.RenderBindingAudit;
import com.teenkung.packforge.paging.internal.mc26_3.render.SpriteIdPhysicalResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Function;

@Mixin(SpriteId.class)
abstract class SpriteIdMixin {

    @Inject(
            method = "renderType(Ljava/util/function/Function;)"
                    + "Lnet/minecraft/client/renderer/rendertype/RenderType;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void resourcepackunbounded$physicalRenderType(
            Function<Identifier, RenderType> renderType,
            CallbackInfoReturnable<RenderType> callback
    ) {
        SpriteIdPhysicalResolver.resolve((SpriteId) (Object) this).ifPresent(resolved -> {
            RenderBindingAudit.spriteIdRenderType(resolved.binding());
            callback.setReturnValue(renderType.apply(resolved.binding().physicalTextureId()));
        });
    }
}
