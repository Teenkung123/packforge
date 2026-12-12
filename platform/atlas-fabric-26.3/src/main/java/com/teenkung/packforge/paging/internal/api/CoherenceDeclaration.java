package com.teenkung.packforge.paging.internal.api;

import java.util.Objects;
import java.util.Set;

/**
 * Declares sprites which must remain on one physical page and share a scale factor.
 */
public record CoherenceDeclaration(
        AtlasFamilyKey family,
        String groupId,
        Set<ResourceKey> sprites,
        String providerId
) {
    public CoherenceDeclaration {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(groupId, "groupId");
        if (groupId.isBlank()) {
            throw new IllegalArgumentException("groupId must not be blank");
        }
        sprites = Set.copyOf(Objects.requireNonNull(sprites, "sprites"));
        if (sprites.size() < 2) {
            throw new IllegalArgumentException("A coherent group requires at least two sprites");
        }
        Objects.requireNonNull(providerId, "providerId");
        if (providerId.isBlank()) {
            throw new IllegalArgumentException("providerId must not be blank");
        }
    }
}
