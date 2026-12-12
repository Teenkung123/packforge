package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

final class PagedTextureAtlasSprite extends TextureAtlasSprite implements PagedSpriteMetadata {

    private final AtlasFamily family;
    private final long generation;
    private final int pageIndex;
    private final Identifier physicalTextureId;

    PagedTextureAtlasSprite(
            AtlasFamily family,
            long generation,
            int pageIndex,
            Identifier atlasLocation,
            SpriteContents contents,
            int atlasWidth,
            int atlasHeight,
            int x,
            int y,
            int padding
    ) {
        super(atlasLocation, contents, atlasWidth, atlasHeight, x, y, padding);
        this.family = family;
        this.generation = generation;
        this.pageIndex = pageIndex;
        this.physicalTextureId = atlasLocation;
    }

    @Override public AtlasFamily family() { return family; }
    @Override public long generation() { return generation; }
    @Override public int pageIndex() { return pageIndex; }
    @Override public Identifier physicalTextureId() { return physicalTextureId; }
}
