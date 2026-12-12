package com.teenkung.packforge.paging.internal.api;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Immutable exact terrain-sprite semantic declaration supplied by an advisor. */
public record TerrainSemanticDeclaration(
        String modelId,
        Set<ResourceKey> translucentTerrainSprites,
        Set<ResourceKey> opaqueOrCutoutTerrainSprites,
        boolean requiresCanonicalTranslucentPage
) {
    public TerrainSemanticDeclaration {
        modelId = requireText(modelId, "modelId");
        translucentTerrainSprites = immutableSprites(translucentTerrainSprites, "translucentTerrainSprites");
        opaqueOrCutoutTerrainSprites = immutableSprites(
                opaqueOrCutoutTerrainSprites,
                "opaqueOrCutoutTerrainSprites"
        );
        Set<ResourceKey> overlap = new LinkedHashSet<>(translucentTerrainSprites);
        overlap.retainAll(opaqueOrCutoutTerrainSprites);
        if (!overlap.isEmpty()) {
            throw new IllegalArgumentException("A terrain sprite cannot be both translucent and opaque/cutout: " + overlap);
        }
        if (requiresCanonicalTranslucentPage && translucentTerrainSprites.isEmpty()) {
            throw new IllegalArgumentException("Canonical translucent page requirement needs a translucent sprite");
        }
    }

    private static Set<ResourceKey> immutableSprites(Set<ResourceKey> sprites, String name) {
        Objects.requireNonNull(sprites, name);
        LinkedHashSet<ResourceKey> copy = new LinkedHashSet<>();
        for (ResourceKey sprite : sprites) copy.add(Objects.requireNonNull(sprite, name + " contains null"));
        return Set.copyOf(copy);
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
