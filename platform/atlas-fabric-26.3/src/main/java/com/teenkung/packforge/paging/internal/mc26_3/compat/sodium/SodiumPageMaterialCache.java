package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import java.util.IdentityHashMap;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;

/**
 * Bounded, generation-scoped page material cache. Sodium material bits contain
 * alpha and mip parameters only, so replacing the pass must preserve the packed
 * value exactly.
 */
public final class SodiumPageMaterialCache {

    private static final int MAX_CANONICAL_MATERIALS = 64;

    private final SodiumPagePassRegistry registry;
    private final Map<Material, Material[]> cache = new IdentityHashMap<>();

    SodiumPageMaterialCache(SodiumPagePassRegistry registry) {
        this.registry = registry;
    }

    public synchronized Material pageMaterial(Material canonical, int pageIndex) {
        if (pageIndex == 0) {
            return canonical;
        }
        registry.semanticPass(canonical.pass);
        Material[] pages = cache.get(canonical);
        if (pages == null) {
            if (cache.size() >= MAX_CANONICAL_MATERIALS) {
                throw new IllegalStateException("Sodium page material cache exceeded its bounded key set");
            }
            pages = new Material[registry.pageCount()];
            pages[0] = canonical;
            cache.put(canonical, pages);
        }
        Material material = pages[pageIndex];
        if (material == null) {
            material = new Material(
                registry.passFor(canonical.pass, pageIndex),
                canonical.alphaCutoff,
                canonical.mipped
            );
            if (material.bits() != canonical.bits()) {
                throw new IllegalStateException("Page material changed Sodium's packed material bits");
            }
            pages[pageIndex] = material;
        }
        return material;
    }

    public synchronized int canonicalMaterialCount() {
        return cache.size();
    }

    public synchronized void clear() {
        cache.clear();
    }
}
