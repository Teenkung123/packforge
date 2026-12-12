package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public final class PhysicalAtlasPage {

    private final int pageIndex;
    private final Identifier textureId;
    private final int width;
    private final int height;
    private final SpriteLoader.Preparations preparations;
    private @Nullable TextureAtlas registeredAtlas;

    public PhysicalAtlasPage(
            int pageIndex,
            Identifier textureId,
            int width,
            int height,
            SpriteLoader.Preparations preparations
    ) {
        if (pageIndex < 0 || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Invalid physical atlas page");
        }
        this.pageIndex = pageIndex;
        this.textureId = Objects.requireNonNull(textureId, "textureId");
        this.width = width;
        this.height = height;
        this.preparations = Objects.requireNonNull(preparations, "preparations");
        if (preparations.width() != width || preparations.height() != height) {
            throw new IllegalArgumentException("Page dimensions and preparations disagree");
        }
    }

    public int pageIndex() {
        return pageIndex;
    }

    public Identifier textureId() {
        return textureId;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public SpriteLoader.Preparations preparations() {
        return preparations;
    }

    public @Nullable TextureAtlas registeredAtlas() {
        return registeredAtlas;
    }

    public void markRegistered(TextureAtlas atlas) {
        if (pageIndex == 0) {
            throw new IllegalStateException("Canonical page zero is owned by AtlasManager");
        }
        if (!textureId.equals(atlas.location())) {
            throw new IllegalArgumentException("Registered atlas has the wrong texture ID");
        }
        registeredAtlas = atlas;
    }
}
