package com.teenkung.packforge.paging.internal.api;

import java.util.Objects;

/**
 * Identifies one canonical logical atlas family without importing Minecraft classes.
 */
public record AtlasFamilyKey(ResourceKey atlasTexture) implements Comparable<AtlasFamilyKey> {

    public static final AtlasFamilyKey BLOCKS =
            new AtlasFamilyKey(ResourceKey.parse("minecraft:textures/atlas/blocks.png"));
    public static final AtlasFamilyKey ITEMS =
            new AtlasFamilyKey(ResourceKey.parse("minecraft:textures/atlas/items.png"));
    public static final AtlasFamilyKey PARTICLES =
            new AtlasFamilyKey(ResourceKey.parse("minecraft:textures/atlas/particles.png"));

    public AtlasFamilyKey {
        Objects.requireNonNull(atlasTexture, "atlasTexture");
    }

    public static AtlasFamilyKey parse(String value) {
        return new AtlasFamilyKey(ResourceKey.parse(value));
    }

    @Override
    public int compareTo(AtlasFamilyKey other) {
        return atlasTexture.compareTo(other.atlasTexture);
    }

    @Override
    public String toString() {
        return atlasTexture.toString();
    }
}
