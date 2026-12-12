package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.FluidSpriteDiscoveryCache;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;

import java.util.IdentityHashMap;
import java.util.Map;

public final class FluidPageZeroSafety {

    private static final Map<FluidModel, Boolean> VERIFIED_MODELS = new IdentityHashMap<>();
    private static long verifiedGeneration = Long.MIN_VALUE;

    private FluidPageZeroSafety() {
    }

    public static void requirePageZero(FluidModel model) {
        FluidSpriteDiscoveryCache.instance().observe(model);
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        long generation = registry.generation();
        synchronized (VERIFIED_MODELS) {
            if (verifiedGeneration != generation) {
                VERIFIED_MODELS.clear();
                verifiedGeneration = generation;
            }
            if (VERIFIED_MODELS.putIfAbsent(model, Boolean.TRUE) != null) {
                return;
            }
        }
        requirePageZero(model.stillMaterial(), registry);
        requirePageZero(model.flowingMaterial(), registry);
        if (model.overlayMaterial() != null) {
            requirePageZero(model.overlayMaterial(), registry);
        }
    }

    private static void requirePageZero(Material.Baked material, AtlasPageRegistry registry) {
        int page = registry.pageIndexOf(material.sprite().atlasLocation());
        if (page != 0) {
            throw new IllegalStateException(
                    "Fluid sprite " + material.sprite().contents().name()
                            + " resolved to physical page " + page
                            + "; fluid rendering requires page zero"
            );
        }
    }
}
