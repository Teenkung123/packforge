package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * Immutable tuple tying a sprite's baked UV basis to the texture that must be
 * bound when that sprite is rendered.  Rendering must use {@link
 * #physicalTextureId()}; validation may use {@link #logicalTextureId()}.
 */
public record SpritePhysicalBinding(
        AtlasFamily family,
        long generation,
        int pageIndex,
        Identifier spriteId,
        Identifier logicalTextureId,
        Identifier physicalTextureId,
        float u0,
        float u1,
        float v0,
        float v1
) {
    public SpritePhysicalBinding {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(spriteId, "spriteId");
        Objects.requireNonNull(logicalTextureId, "logicalTextureId");
        Objects.requireNonNull(physicalTextureId, "physicalTextureId");
        if (pageIndex < 0) throw new IllegalArgumentException("pageIndex must not be negative");
        if (!logicalTextureId.equals(family.canonicalTextureId())) {
            throw new IllegalArgumentException("logical texture must be the family canonical texture");
        }
        if (pageIndex == 0 && !physicalTextureId.equals(logicalTextureId)) {
            throw new IllegalArgumentException("page zero must use the canonical texture");
        }
        if (pageIndex > 0 && physicalTextureId.equals(logicalTextureId)) {
            throw new IllegalArgumentException("side page must use a physical side-page texture");
        }
    }

    public boolean isPageZero() {
        return pageIndex == 0;
    }

    public boolean isCurrentGeneration(long committedGeneration) {
        return generation == committedGeneration;
    }
}
