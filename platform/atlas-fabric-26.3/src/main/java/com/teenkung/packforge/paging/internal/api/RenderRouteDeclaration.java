package com.teenkung.packforge.paging.internal.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Immutable render-route declaration supplied by an {@link AtlasRenderRouteAdvisor}. */
public record RenderRouteDeclaration(
        RenderRoutePolicy policy,
        String routeId,
        Optional<String> canonicalTextureSlot,
        List<ResourceKey> coherentSprites
) {
    public RenderRouteDeclaration {
        policy = Objects.requireNonNull(policy, "policy");
        routeId = requireText(routeId, "routeId");
        canonicalTextureSlot = Objects.requireNonNull(canonicalTextureSlot, "canonicalTextureSlot")
                .map(value -> requireText(value, "canonicalTextureSlot"));
        coherentSprites = immutableSprites(coherentSprites);
    }

    private static List<ResourceKey> immutableSprites(List<ResourceKey> sprites) {
        Objects.requireNonNull(sprites, "coherentSprites");
        List<ResourceKey> copy = new ArrayList<>(sprites.size());
        for (ResourceKey sprite : sprites) {
            copy.add(Objects.requireNonNull(sprite, "coherentSprites contains null"));
        }
        return List.copyOf(copy);
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
