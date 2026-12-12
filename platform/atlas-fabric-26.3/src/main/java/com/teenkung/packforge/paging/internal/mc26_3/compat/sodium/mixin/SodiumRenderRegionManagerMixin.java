package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumGenerationGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Collection;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.BuilderTaskOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = RenderRegionManager.class, remap = false)
public abstract class SodiumRenderRegionManagerMixin {

    @ModifyVariable(
        method = "uploadResults(Ljava/util/Collection;"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/UniformBufferManager;)V",
        at = @At("HEAD"),
        argsOnly = true
    )
    private Collection<BuilderTaskOutput> resourcepackunbounded$rejectStaleOutputs(
        Collection<BuilderTaskOutput> results
    ) {
        Collection<BuilderTaskOutput> current = SodiumGenerationGuard.currentOutputs(results);
        current.stream()
                .filter(ChunkBuildOutput.class::isInstance)
                .map(ChunkBuildOutput.class::cast)
                .filter(output -> output.getMesh(DefaultTerrainRenderPasses.TRANSLUCENT) != null)
                .forEach(output -> SodiumCompatDiagnostics.recordTranslucentMeshUpload());
        return current;
    }

    @ModifyExpressionValue(
        method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;"
            + "Ljava/util/Collection;"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/UniformBufferManager;)V",
        at = @At(
            value = "FIELD",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/DefaultTerrainRenderPasses;"
                + "ALL:[Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;",
            opcode = org.objectweb.asm.Opcodes.GETSTATIC
        )
    )
    private TerrainRenderPass[] resourcepackunbounded$uploadAndRemovePagePasses(
        TerrainRenderPass[] canonicalPasses
    ) {
        return SodiumCompatBootstrap.currentRegistry().storagePassesInIndexOrder();
    }

}
