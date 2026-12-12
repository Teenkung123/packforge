package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.PagedSpriteMetadata;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Rebinds long-lived render objects, such as particles, after an atlas
 * generation has been replaced and its physical page textures are retired.
 */
public final class CurrentGenerationSpriteResolver {

    private CurrentGenerationSpriteResolver() {
    }

    public static TextureAtlasSprite resolve(TextureAtlasSprite sprite) {
        if (!(sprite instanceof PagedSpriteMetadata metadata)) {
            return sprite;
        }
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        if (metadata.generation() >= registry.generation()) {
            return sprite;
        }
        AtlasPageSnapshot current = registry.snapshot(metadata.family()).orElse(null);
        if (current == null || current.generation() <= metadata.generation()) {
            return sprite;
        }
        TextureAtlasSprite replacement = current.logicalSprite(sprite.contents().name());
        if (replacement != null) {
            return replacement;
        }
        TextureAtlasSprite missing = current.logicalSprite(MissingTextureAtlasSprite.getLocation());
        return missing == null ? sprite : missing;
    }
}
