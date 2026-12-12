package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.resources.Identifier;

/**
 * Immutable, generation-scoped Sodium pass registry.
 */
public final class SodiumPagePassRegistry {

    public static final int MAX_PAGES = 16;

    private final long generation;
    private final List<Identifier> textureIds;
    private final Map<Identifier, Integer> texturePages;
    private final List<TerrainRenderPass> solidPasses;
    private final List<TerrainRenderPass> cutoutPasses;
    private final List<TerrainRenderPass> activeOpaquePasses;
    private final Set<TerrainRenderPass> ownedPagePasses;
    private final Set<TerrainRenderPass> retiredPasses;
    private final List<TerrainRenderPass> storagePasses;
    private final Map<TerrainRenderPass, Integer> storagePassIndices;
    private final SodiumPageMaterialCache materialCache;

    private SodiumPagePassRegistry(
        long generation,
        List<Identifier> textureIds,
        Set<TerrainRenderPass> retiredPasses
    ) {
        if (generation < 0) {
            throw new IllegalArgumentException("generation must be non-negative");
        }
        if (textureIds.isEmpty() || textureIds.size() > MAX_PAGES) {
            throw new IllegalArgumentException("Sodium block page count must be between 1 and " + MAX_PAGES);
        }
        if (!AtlasFamilyRegistry.BLOCKS.canonicalTextureId().equals(textureIds.getFirst())) {
            throw new IllegalArgumentException("Sodium page zero must use the canonical blocks atlas");
        }

        LinkedHashMap<Identifier, Integer> indexedTextures = new LinkedHashMap<>();
        for (int pageIndex = 0; pageIndex < textureIds.size(); pageIndex++) {
            Identifier textureId = Objects.requireNonNull(textureIds.get(pageIndex), "textureId");
            if (indexedTextures.put(textureId, pageIndex) != null) {
                throw new IllegalArgumentException("Duplicate physical block page texture: " + textureId);
            }
        }

        this.generation = generation;
        this.textureIds = List.copyOf(textureIds);
        this.texturePages = Map.copyOf(indexedTextures);

        ArrayList<TerrainRenderPass> solid = new ArrayList<>(textureIds.size());
        ArrayList<TerrainRenderPass> cutout = new ArrayList<>(textureIds.size());
        Set<TerrainRenderPass> owned = Collections.newSetFromMap(new IdentityHashMap<>());
        solid.add(DefaultTerrainRenderPasses.SOLID);
        cutout.add(DefaultTerrainRenderPasses.CUTOUT);
        for (int pageIndex = 1; pageIndex < textureIds.size(); pageIndex++) {
            PagedSodiumTerrainPass solidPass = new PagedSodiumTerrainPass(
                DefaultTerrainRenderPasses.SOLID,
                pageIndex,
                textureIds.get(pageIndex),
                generation
            );
            PagedSodiumTerrainPass cutoutPass = new PagedSodiumTerrainPass(
                DefaultTerrainRenderPasses.CUTOUT,
                pageIndex,
                textureIds.get(pageIndex),
                generation
            );
            solid.add(solidPass);
            cutout.add(cutoutPass);
            owned.add(solidPass);
            owned.add(cutoutPass);
        }
        this.solidPasses = List.copyOf(solid);
        this.cutoutPasses = List.copyOf(cutout);

        ArrayList<TerrainRenderPass> opaque = new ArrayList<>(solid.size() + cutout.size());
        opaque.addAll(solid);
        opaque.addAll(cutout);
        this.activeOpaquePasses = List.copyOf(opaque);
        this.ownedPagePasses = Collections.unmodifiableSet(owned);

        Set<TerrainRenderPass> retiredCopy = Collections.newSetFromMap(new IdentityHashMap<>());
        retiredCopy.addAll(retiredPasses);
        this.retiredPasses = Collections.unmodifiableSet(retiredCopy);
        ArrayList<TerrainRenderPass> storage = new ArrayList<>(3 + owned.size());
        storage.add(DefaultTerrainRenderPasses.SOLID);
        storage.add(DefaultTerrainRenderPasses.CUTOUT);
        storage.add(DefaultTerrainRenderPasses.TRANSLUCENT);
        for (int pageIndex = 1; pageIndex < textureIds.size(); pageIndex++) {
            storage.add(solidPasses.get(pageIndex));
            storage.add(cutoutPasses.get(pageIndex));
        }
        this.storagePasses = List.copyOf(storage);
        this.storagePassIndices = indexStoragePasses(storage);
        this.materialCache = new SodiumPageMaterialCache(this);
    }

    private SodiumPagePassRegistry(
        SodiumPagePassRegistry source,
        Set<TerrainRenderPass> retiredPasses,
        List<TerrainRenderPass> storagePasses
    ) {
        this.generation = source.generation;
        this.textureIds = source.textureIds;
        this.texturePages = source.texturePages;
        this.solidPasses = source.solidPasses;
        this.cutoutPasses = source.cutoutPasses;
        this.activeOpaquePasses = source.activeOpaquePasses;
        this.ownedPagePasses = source.ownedPagePasses;
        Set<TerrainRenderPass> retiredCopy = Collections.newSetFromMap(new IdentityHashMap<>());
        retiredCopy.addAll(retiredPasses);
        this.retiredPasses = Collections.unmodifiableSet(retiredCopy);
        this.storagePasses = List.copyOf(storagePasses);
        this.storagePassIndices = indexStoragePasses(storagePasses);
        this.materialCache = source.materialCache;
    }

    private static Map<TerrainRenderPass, Integer> indexStoragePasses(List<TerrainRenderPass> passes) {
        if (passes.size() > 256) {
            throw new IllegalStateException("Sodium terrain pass registry exceeds packed owner-index capacity");
        }
        IdentityHashMap<TerrainRenderPass, Integer> indices = new IdentityHashMap<>();
        for (int index = 0; index < passes.size(); index++) {
            if (indices.put(passes.get(index), index) != null) {
                throw new IllegalStateException("Duplicate Sodium terrain pass in storage registry");
            }
        }
        return Collections.unmodifiableMap(indices);
    }

    public static SodiumPagePassRegistry create(long generation, List<Identifier> textureIds) {
        return new SodiumPagePassRegistry(generation, textureIds, Set.of());
    }

    public long generation() {
        return generation;
    }

    public int pageCount() {
        return textureIds.size();
    }

    public List<Identifier> textureIds() {
        return textureIds;
    }

    public TerrainRenderPass passFor(TerrainRenderPass semantic, int pageIndex) {
        TerrainRenderPass unwrapped = semanticPass(semantic);
        if (pageIndex < 0 || pageIndex >= pageCount()) {
            throw new IllegalArgumentException("Page " + pageIndex + " is outside the committed Sodium page set");
        }
        if (unwrapped == DefaultTerrainRenderPasses.SOLID) {
            return solidPasses.get(pageIndex);
        }
        if (unwrapped == DefaultTerrainRenderPasses.CUTOUT) {
            return cutoutPasses.get(pageIndex);
        }
        if (unwrapped == DefaultTerrainRenderPasses.TRANSLUCENT) {
            if (pageIndex != 0) {
                throw new IllegalStateException("Translucent terrain must use canonical blocks page 0");
            }
            return DefaultTerrainRenderPasses.TRANSLUCENT;
        }
        throw new IllegalArgumentException("Unsupported Sodium semantic pass/page combination");
    }

    public TerrainRenderPass semanticPass(TerrainRenderPass physicalPass) {
        if (physicalPass instanceof PagedSodiumTerrainPass pagedPass) {
            return pagedPass.semanticPass();
        }
        if (physicalPass == DefaultTerrainRenderPasses.SOLID
            || physicalPass == DefaultTerrainRenderPasses.CUTOUT
            || physicalPass == DefaultTerrainRenderPasses.TRANSLUCENT) {
            return physicalPass;
        }
        throw new IllegalArgumentException("Unknown Sodium terrain pass");
    }

    public int pageIndex(Identifier physicalTextureId) {
        Integer pageIndex = texturePages.get(physicalTextureId);
        if (pageIndex != null) {
            return pageIndex;
        }
        if (pageCount() == 1) {
            return 0;
        }
        throw new IllegalStateException(
            "Block sprite references an uncommitted physical atlas page: " + physicalTextureId
        );
    }

    public boolean owns(TerrainRenderPass pass) {
        return pass == DefaultTerrainRenderPasses.SOLID
            || pass == DefaultTerrainRenderPasses.CUTOUT
            || pass == DefaultTerrainRenderPasses.TRANSLUCENT
            || ownedPagePasses.contains(pass);
    }

    public List<TerrainRenderPass> activeOpaquePassesInDrawOrder() {
        return activeOpaquePasses;
    }

    int activeTranslucentPassCount() {
        return 1;
    }

    /**
     * Stable pass order used by Sodium's packed render-region owner indices.
     * Retired passes keep their old slots until the managed renderer reload has
     * completed, while replacement passes are appended to fresh slots.
     */
    public TerrainRenderPass[] storagePassesInIndexOrder() {
        return storagePasses.toArray(TerrainRenderPass[]::new);
    }

    public int storagePassIndex(TerrainRenderPass pass) {
        Integer index = storagePassIndices.get(pass);
        if (index == null) {
            throw new IllegalArgumentException("Unknown Sodium terrain pass storage index");
        }
        return index;
    }

    public TerrainRenderPass storagePassAt(int index) {
        return storagePasses.get(index);
    }

    public int storagePassCount() {
        return storagePasses.size();
    }

    public TerrainRenderPass[] usedPassesInFinishOrder(Set<TerrainRenderPass> usedPasses) {
        ArrayList<TerrainRenderPass> ordered = new ArrayList<>();
        for (TerrainRenderPass pass : activeOpaquePasses) {
            if (usedPasses.contains(pass)) {
                ordered.add(pass);
            }
        }
        if (usedPasses.contains(DefaultTerrainRenderPasses.TRANSLUCENT)) {
            ordered.add(DefaultTerrainRenderPasses.TRANSLUCENT);
        }
        for (TerrainRenderPass pass : usedPasses) {
            if (!ordered.contains(pass)) {
                throw new IllegalStateException("Chunk build used a pass outside its captured Sodium registry");
            }
        }
        return ordered.toArray(TerrainRenderPass[]::new);
    }

    public SodiumPageMaterialCache materialCache() {
        return materialCache;
    }

    SodiumPagePassRegistry withRetiredPassesFrom(SodiumPagePassRegistry previous) {
        Set<TerrainRenderPass> retired = Collections.newSetFromMap(new IdentityHashMap<>());
        retired.addAll(previous.ownedPagePasses);
        retired.addAll(previous.retiredPasses);
        ArrayList<TerrainRenderPass> storage = new ArrayList<>(previous.storagePasses);
        Set<TerrainRenderPass> indexed = Collections.newSetFromMap(new IdentityHashMap<>());
        indexed.addAll(storage);
        Set<TerrainRenderPass> protectedPreviousPasses =
            Collections.newSetFromMap(new IdentityHashMap<>());
        protectedPreviousPasses.add(DefaultTerrainRenderPasses.SOLID);
        protectedPreviousPasses.add(DefaultTerrainRenderPasses.CUTOUT);
        protectedPreviousPasses.add(DefaultTerrainRenderPasses.TRANSLUCENT);
        protectedPreviousPasses.addAll(previous.ownedPagePasses);
        protectedPreviousPasses.addAll(previous.retiredPasses);
        ArrayList<Integer> reusableIndices = new ArrayList<>();
        for (int index = 0; index < storage.size(); index++) {
            if (!protectedPreviousPasses.contains(storage.get(index))) {
                reusableIndices.add(index);
            }
        }
        int reusableCursor = 0;
        for (TerrainRenderPass pass : storagePasses) {
            if (indexed.add(pass)) {
                if (reusableCursor < reusableIndices.size()) {
                    storage.set(reusableIndices.get(reusableCursor++), pass);
                } else {
                    storage.add(pass);
                }
            }
        }
        return new SodiumPagePassRegistry(this, retired, storage);
    }

    SodiumPagePassRegistry withoutRetiredPasses() {
        return retiredPasses.isEmpty()
            ? this
            : new SodiumPagePassRegistry(this, Set.of(), storagePasses);
    }
}
