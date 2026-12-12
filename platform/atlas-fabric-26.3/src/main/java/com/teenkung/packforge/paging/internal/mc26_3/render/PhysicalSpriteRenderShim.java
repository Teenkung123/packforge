package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

import java.util.Optional;

public final class PhysicalSpriteRenderShim {

    private PhysicalSpriteRenderShim() {
    }

    /**
     * Version-specific public bridge for renderers that receive a resolved
     * Minecraft 26.1 sprite.
     */
    public static Optional<SpritePhysicalBinding> binding(TextureAtlasSprite sprite) {
        return AtlasSpriteIdentity.binding(sprite);
    }

    public static Identifier physicalTexture(TextureAtlasSprite sprite) {
        return AtlasSpriteIdentity.physicalTexture(sprite);
    }

    /**
     * Retextures a standard RenderType without changing its pipeline semantics.
     * Unsupported managed routes fail explicitly instead of sampling a wrong atlas.
     */
    public static RenderType retexture(
            RenderType original,
            TextureAtlasSprite sprite,
            String providerId,
            String declaredTextureSlot
    ) {
        PhysicalRenderTypeRetexturer.Selection selection =
                PhysicalRenderTypeRetexturer.select(
                        RenderRoute.EXTERNAL_DECLARED_ADAPTER,
                        original,
                        sprite,
                        declaredTextureSlot
                );
        if (!selection.canRetexture()) {
            RenderBindingAudit.ambiguousDeclaredRoute(
                    AtlasSpriteIdentity.binding(sprite).orElse(null),
                    providerId,
                    selection.reason()
            );
            throw new IllegalStateException(
                    "Cannot safely retexture managed sprite " + sprite.contents().name()
                            + ": " + selection.reason()
            );
        }
        AtlasSpriteIdentity.binding(sprite).ifPresent(binding ->
                RenderBindingAudit.explicitAdapterRetexture(binding, providerId));
        return selection.renderType();
    }

}
