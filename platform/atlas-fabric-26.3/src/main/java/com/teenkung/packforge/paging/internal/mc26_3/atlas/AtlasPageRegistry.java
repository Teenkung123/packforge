package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class AtlasPageRegistry {

    private static final AtlasPageRegistry INSTANCE = new AtlasPageRegistry();

    private final AtomicReference<AtlasRegistryState> state = new AtomicReference<>(new AtlasRegistryState(-1, Map.of()));

    private AtlasPageRegistry() {
    }

    public static AtlasPageRegistry instance() {
        return INSTANCE;
    }

    public synchronized boolean publish(AtlasPageSnapshot snapshot) {
        AtlasRegistryState current = state.get();
        if (snapshot.generation() < current.generation()) {
            return false;
        }
        Map<AtlasFamilyKey, AtlasPageSnapshot> next = new LinkedHashMap<>(current.snapshots());
        next.put(snapshot.family().id(), snapshot);
        state.set(new AtlasRegistryState(Math.max(current.generation(), snapshot.generation()), next));
        return true;
    }

    public synchronized void publishAll(long generation, Collection<AtlasPageSnapshot> replacements) {
        commitTransaction(generation, replacements, Set.of());
    }

    /** Publishes a complete, non-empty generation as one visible state transition. */
    public synchronized RegistryCommitResult commitTransaction(
            long generation,
            Collection<AtlasPageSnapshot> replacements,
            Set<AtlasFamily> retiredFamilies
    ) {
        validateTransaction(generation, replacements);
        AtlasRegistryState previous = state.get();
        Map<AtlasFamilyKey, AtlasPageSnapshot> next = new LinkedHashMap<>(previous.snapshots());
        for (AtlasPageSnapshot replacement : replacements) {
            next.put(replacement.family().id(), replacement);
        }
        retiredFamilies.forEach(family -> next.remove(family.id()));
        AtlasRegistryState committed = new AtlasRegistryState(generation, next);
        state.set(committed);
        return new RegistryCommitResult(previous, committed);
    }

    public synchronized void validateTransaction(
            long generation,
            Collection<AtlasPageSnapshot> replacements
    ) {
        if (replacements.isEmpty()) {
            throw new IllegalArgumentException("Cannot publish an empty atlas transaction");
        }
        AtlasRegistryState previous = state.get();
        if (generation <= previous.generation()) {
            throw new IllegalStateException("Cannot publish a stale or duplicate atlas generation");
        }
        Set<Identifier> ids = new java.util.HashSet<>();
        for (AtlasPageSnapshot replacement : replacements) {
            if (replacement.generation() != generation || replacement.pages().isEmpty()) {
                throw new IllegalArgumentException("Invalid snapshot transaction");
            }
            if (!replacement.pages().getFirst().textureId().equals(replacement.family().canonicalTextureId())) {
                throw new IllegalArgumentException("Page zero must use the canonical texture ID");
            }
            for (PhysicalAtlasPage page : replacement.pages().subList(1, replacement.pages().size())) {
                if (!ids.add(page.textureId())) {
                    throw new IllegalArgumentException("Duplicate physical atlas texture ID in transaction");
                }
            }
        }
    }

    public synchronized boolean rollback(RegistryCommitResult transaction) {
        if (state.get() != transaction.committed()) {
            return false;
        }
        state.set(transaction.previous());
        return true;
    }

    public Optional<AtlasPageSnapshot> snapshot(AtlasFamily family) {
        return Optional.ofNullable(state.get().snapshots().get(family.id()));
    }

    public Optional<AtlasPageSnapshot> snapshot(AtlasFamilyKey family) {
        return Optional.ofNullable(state.get().snapshots().get(family));
    }

    public Optional<AtlasPageSnapshot> familyForTexture(Identifier textureId) {
        return state.get().snapshots().values().stream().filter(snapshot -> snapshot.containsTexture(textureId)).findFirst();
    }

    public boolean isTextureInFamily(Identifier textureId, AtlasFamily family) {
        AtlasPageSnapshot snapshot = state.get().snapshots().get(family.id());
        if (snapshot != null) {
            return snapshot.containsTexture(textureId);
        }
        return family.canonicalTextureId().equals(textureId);
    }

    public int pageIndexOf(Identifier textureId) {
        return familyForTexture(textureId).map(snapshot -> snapshot.pageIndexOfTexture(textureId)).orElse(-1);
    }

    public @Nullable TextureAtlasSprite logicalLookup(Identifier canonicalTextureId, Identifier spriteId) {
        AtlasFamily family = AtlasFamilyRegistry.byCanonicalTexture(canonicalTextureId).orElse(null);
        if (family == null) {
            return null;
        }
        AtlasPageSnapshot snapshot = state.get().snapshots().get(family.id());
        return snapshot == null ? null : snapshot.logicalSprite(spriteId);
    }

    public long generation() {
        return state.get().generation();
    }

    public synchronized void clear() {
        state.set(new AtlasRegistryState(-1, Map.of()));
    }

    public synchronized Optional<AtlasPageSnapshot> retire(AtlasFamily family, long generation) {
        AtlasRegistryState current = state.get();
        if (generation < current.generation()) {
            return Optional.empty();
        }
        Map<AtlasFamilyKey, AtlasPageSnapshot> next = new LinkedHashMap<>(current.snapshots());
        AtlasPageSnapshot removed = next.remove(family.id());
        state.set(new AtlasRegistryState(generation, next));
        return Optional.ofNullable(removed);
    }

    public record AtlasRegistryState(long generation, Map<AtlasFamilyKey, AtlasPageSnapshot> snapshots) {
        public AtlasRegistryState {
            snapshots = Map.copyOf(snapshots);
        }
    }

    public record RegistryCommitResult(AtlasRegistryState previous, AtlasRegistryState committed) {
    }
}
