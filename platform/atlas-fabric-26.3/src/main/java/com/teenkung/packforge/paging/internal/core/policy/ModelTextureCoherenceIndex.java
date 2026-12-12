package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Bounded model-to-texture relationship index for an explicitly selected lossy
 * planner. It is intentionally not consulted by strict-lossless planning.
 */
public final class ModelTextureCoherenceIndex {

    private final int maximumTexturesPerModel;
    private final Map<ResourceKey, Set<ResourceKey>> texturesByModel = new LinkedHashMap<>();
    private final Map<ResourceKey, Set<ResourceKey>> modelsByTexture = new LinkedHashMap<>();

    public ModelTextureCoherenceIndex(int maximumTexturesPerModel) {
        if (maximumTexturesPerModel <= 0) {
            throw new IllegalArgumentException("maximumTexturesPerModel must be positive");
        }
        this.maximumTexturesPerModel = maximumTexturesPerModel;
    }

    /** Returns false when an unusually broad model is deliberately excluded. */
    public boolean record(ResourceKey model, Collection<ResourceKey> textures) {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(textures, "textures");
        Set<ResourceKey> normalized = new LinkedHashSet<>(textures);
        if (normalized.isEmpty() || normalized.size() > maximumTexturesPerModel) {
            return false;
        }
        Set<ResourceKey> previous = texturesByModel.put(model, Set.copyOf(normalized));
        if (previous != null) {
            previous.forEach(texture -> modelsByTexture.computeIfPresent(texture, (ignored, models) -> {
                Set<ResourceKey> next = new LinkedHashSet<>(models);
                next.remove(model);
                return next.isEmpty() ? null : Set.copyOf(next);
            }));
        }
        normalized.forEach(texture -> modelsByTexture.merge(texture, Set.of(model), (left, right) -> {
            Set<ResourceKey> merged = new LinkedHashSet<>(left);
            merged.addAll(right);
            return Set.copyOf(merged);
        }));
        return true;
    }

    public Set<ResourceKey> texturesFor(ResourceKey model) {
        return texturesByModel.getOrDefault(model, Set.of());
    }

    public Set<ResourceKey> modelsFor(ResourceKey texture) {
        return modelsByTexture.getOrDefault(texture, Set.of());
    }

    public int modelCount() {
        return texturesByModel.size();
    }
}
