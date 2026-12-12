package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Resolves allocator owner indices through the generation-stable page-pass
 * registry. Sodium's canonical ALL array has only three entries and cannot
 * identify side-page allocations when the arena relocates a segment.
 */
@Mixin(value = RenderRegion.class, remap = false)
public abstract class SodiumRenderRegionMixin {

    @ModifyExpressionValue(
        method = "onGeometrySegmentChange(I)V",
        at = @At(
            value = "FIELD",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/DefaultTerrainRenderPasses;"
                + "ALL:[Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;",
            opcode = org.objectweb.asm.Opcodes.GETSTATIC
        )
    )
    private TerrainRenderPass[] resourcepackunbounded$resolvePackedStoragePass(
        TerrainRenderPass[] canonicalPasses
    ) {
        return SodiumCompatBootstrap.currentRegistry().storagePassesInIndexOrder();
    }
}
