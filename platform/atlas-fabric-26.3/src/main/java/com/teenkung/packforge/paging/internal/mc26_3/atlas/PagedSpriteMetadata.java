package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.resources.Identifier;

/** Immutable identity carried by sprites produced during the current reload. */
public interface PagedSpriteMetadata {

    AtlasFamily family();

    long generation();

    int pageIndex();

    Identifier physicalTextureId();
}
