package com.teenkung.packforge.paging.internal.api;

import java.util.Objects;
import java.util.Set;

/**
 * Page-zero pins registered before reload planning starts.
 */
public record AtlasPinDeclaration(
        AtlasFamilyKey family,
        Set<ResourceKey> sprites,
        String providerId
) {
    public AtlasPinDeclaration {
        Objects.requireNonNull(family, "family");
        sprites = Set.copyOf(Objects.requireNonNull(sprites, "sprites"));
        if (sprites.isEmpty()) {
            throw new IllegalArgumentException("A pin declaration must contain at least one sprite");
        }
        providerId = requireProviderId(providerId);
    }

    private static String requireProviderId(String value) {
        Objects.requireNonNull(value, "providerId");
        if (value.isBlank()) {
            throw new IllegalArgumentException("providerId must not be blank");
        }
        return value;
    }
}
