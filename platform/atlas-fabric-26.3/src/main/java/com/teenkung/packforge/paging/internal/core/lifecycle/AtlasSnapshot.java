package com.teenkung.packforge.paging.internal.core.lifecycle;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Loader-neutral logical-to-physical identity snapshot.
 */
public final class AtlasSnapshot<T> implements AutoCloseable {

    private final AtlasFamilyKey family;
    private final GenerationToken token;
    private final Map<ResourceKey, PhysicalSprite<T>> logicalSprites;
    private final Map<Integer, Map<ResourceKey, PhysicalSprite<T>>> physicalPages;
    private final Map<Integer, T> missingSprites;
    private final Consumer<T> releaser;
    private boolean closed;

    public AtlasSnapshot(
            AtlasFamilyKey family,
            GenerationToken token,
            Map<ResourceKey, PhysicalSprite<T>> logicalSprites,
            Map<Integer, T> missingSprites,
            Consumer<T> releaser
    ) {
        this.family = Objects.requireNonNull(family, "family");
        this.token = Objects.requireNonNull(token, "token");
        this.logicalSprites = Map.copyOf(Objects.requireNonNull(logicalSprites, "logicalSprites"));
        this.missingSprites = Map.copyOf(Objects.requireNonNull(missingSprites, "missingSprites"));
        this.releaser = Objects.requireNonNull(releaser, "releaser");
        this.physicalPages = buildPhysicalPages(this.logicalSprites);
        validate();
    }

    public AtlasFamilyKey family() {
        return family;
    }

    public GenerationToken token() {
        return token;
    }

    public Map<ResourceKey, PhysicalSprite<T>> logicalSprites() {
        return logicalSprites;
    }

    public Map<Integer, Map<ResourceKey, PhysicalSprite<T>>> physicalPages() {
        return physicalPages;
    }

    public Map<Integer, T> missingSprites() {
        return missingSprites;
    }

    public PhysicalSprite<T> lookup(ResourceKey canonicalSpriteId) {
        PhysicalSprite<T> result = logicalSprites.get(canonicalSpriteId);
        if (result != null) {
            return result;
        }
        T missing = missingSprites.get(0);
        if (missing == null) {
            throw new IllegalStateException("Page zero has no missing sprite");
        }
        return new PhysicalSprite<>(canonicalSpriteId, 0, missing);
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        Set<T> released = Collections.newSetFromMap(new IdentityHashMap<>());
        logicalSprites.values().forEach(sprite -> {
            if (released.add(sprite.contents())) {
                releaser.accept(sprite.contents());
            }
        });
        missingSprites.values().forEach(contents -> {
            if (released.add(contents)) {
                releaser.accept(contents);
            }
        });
    }

    private static <T> Map<Integer, Map<ResourceKey, PhysicalSprite<T>>> buildPhysicalPages(
            Map<ResourceKey, PhysicalSprite<T>> logicalSprites
    ) {
        Map<Integer, Map<ResourceKey, PhysicalSprite<T>>> pages = new LinkedHashMap<>();
        logicalSprites.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                pages.computeIfAbsent(entry.getValue().pageIndex(), ignored -> new LinkedHashMap<>())
                        .put(entry.getKey(), entry.getValue()));
        Map<Integer, Map<ResourceKey, PhysicalSprite<T>>> immutable = new LinkedHashMap<>();
        pages.forEach((page, sprites) -> immutable.put(page, Map.copyOf(sprites)));
        return Map.copyOf(immutable);
    }

    private void validate() {
        if (!missingSprites.containsKey(0)) {
            throw new IllegalArgumentException("Every snapshot requires a page-zero missing sprite");
        }
        Set<T> realContents = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Map.Entry<ResourceKey, PhysicalSprite<T>> entry : logicalSprites.entrySet()) {
            PhysicalSprite<T> sprite = entry.getValue();
            if (!entry.getKey().equals(sprite.logicalId())) {
                throw new IllegalArgumentException("Logical map key does not match sprite identity");
            }
            if (!realContents.add(sprite.contents())) {
                throw new IllegalArgumentException("Real sprite contents occur more than once");
            }
            if (!missingSprites.containsKey(sprite.pageIndex())) {
                throw new IllegalArgumentException("Page " + sprite.pageIndex() + " has no missing sprite");
            }
        }
        Set<T> missingIdentities = Collections.newSetFromMap(new IdentityHashMap<>());
        for (T missing : missingSprites.values()) {
            if (!missingIdentities.add(missing) || realContents.contains(missing)) {
                throw new IllegalArgumentException("Every page needs a distinct missing-sprite identity");
            }
        }
        List<Integer> pages = new ArrayList<>(missingSprites.keySet());
        pages.sort(Integer::compareTo);
        for (int index = 0; index < pages.size(); index++) {
            if (pages.get(index) != index) {
                throw new IllegalArgumentException("Physical page IDs must be contiguous from zero");
            }
        }
    }

    public record PhysicalSprite<T>(ResourceKey logicalId, int pageIndex, T contents) {
        public PhysicalSprite {
            Objects.requireNonNull(logicalId, "logicalId");
            Objects.requireNonNull(contents, "contents");
            if (pageIndex < 0) {
                throw new IllegalArgumentException("pageIndex must not be negative");
            }
        }
    }
}
