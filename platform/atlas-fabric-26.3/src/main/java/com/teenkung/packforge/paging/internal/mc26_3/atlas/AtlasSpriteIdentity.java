package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import java.util.Optional;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

/** Resolves a sprite without requiring a reload to have committed first. */
public final class AtlasSpriteIdentity {

    private AtlasSpriteIdentity() {
    }

    public static Optional<AtlasFamily> family(TextureAtlasSprite sprite) {
        if (sprite instanceof PagedSpriteMetadata paged) {
            return Optional.of(paged.family());
        }
        Identifier texture = sprite.atlasLocation();
        return AtlasFamilyRegistry.byCanonicalTexture(texture)
                .or(() -> AtlasPageRegistry.instance().familyForTexture(texture).map(AtlasPageSnapshot::family));
    }

    public static Optional<SpritePhysicalBinding> binding(TextureAtlasSprite sprite) {
        if (sprite instanceof PagedSpriteMetadata paged) {
            return Optional.of(new SpritePhysicalBinding(paged.family(), paged.generation(), paged.pageIndex(),
                    sprite.contents().name(), paged.family().canonicalTextureId(), paged.physicalTextureId(),
                    sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1()));
        }
        return AtlasFamilyRegistry.byCanonicalTexture(sprite.atlasLocation()).map(family -> new SpritePhysicalBinding(
                family, -1L, 0, sprite.contents().name(), family.canonicalTextureId(), sprite.atlasLocation(),
                sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1()));
    }

    public static boolean isFamily(TextureAtlasSprite sprite, AtlasFamily expected) {
        return family(sprite).map(expected::equals).orElse(false);
    }

    public static Identifier logicalTexture(TextureAtlasSprite sprite) {
        return binding(sprite).map(SpritePhysicalBinding::logicalTextureId).orElse(sprite.atlasLocation());
    }

    public static Identifier physicalTexture(TextureAtlasSprite sprite) {
        return binding(sprite).map(SpritePhysicalBinding::physicalTextureId).orElse(sprite.atlasLocation());
    }

    public static int pageIndex(TextureAtlasSprite sprite) {
        if (sprite instanceof PagedSpriteMetadata paged) {
            return paged.pageIndex();
        }
        return AtlasPageRegistry.instance().pageIndexOf(sprite.atlasLocation());
    }
}
