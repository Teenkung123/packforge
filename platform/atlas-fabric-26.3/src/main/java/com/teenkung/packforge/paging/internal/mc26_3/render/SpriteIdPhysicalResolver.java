package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import java.util.Optional;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;

/**
 * Resolves the sprite and render-type texture from the same {@link SpriteId}.
 * A missing result means that vanilla owns the unmanaged or stale route.
 */
public final class SpriteIdPhysicalResolver {

    private SpriteIdPhysicalResolver() {
    }

    public static Optional<ResolvedSpriteIdBinding> resolve(SpriteId id) {
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        TextureAtlasSprite sprite = registry.logicalLookup(id.atlasLocation(), id.texture());
        if (sprite == null) {
            return Optional.empty();
        }
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(sprite).orElse(null);
        if (binding == null) {
            return Optional.empty();
        }
        long activeGeneration = registry.generation();
        if (binding.generation() >= 0
                && activeGeneration >= 0
                && binding.generation() != activeGeneration) {
            RenderBindingAudit.staleDeclaredRoute(binding, "sprite_id");
            return Optional.empty();
        }
        return Optional.of(new ResolvedSpriteIdBinding(sprite, binding));
    }

    public static Identifier textureFor(SpriteId id) {
        return resolve(id)
                .map(resolved -> resolved.binding().physicalTextureId())
                .orElse(id.atlasLocation());
    }

    public static TextureAtlasSprite spriteFor(SpriteId id, SpriteGetter getter) {
        return resolve(id)
                .map(ResolvedSpriteIdBinding::sprite)
                .orElseGet(() -> getter.get(id));
    }

    public record ResolvedSpriteIdBinding(
            TextureAtlasSprite sprite,
            SpritePhysicalBinding binding
    ) {
    }
}
