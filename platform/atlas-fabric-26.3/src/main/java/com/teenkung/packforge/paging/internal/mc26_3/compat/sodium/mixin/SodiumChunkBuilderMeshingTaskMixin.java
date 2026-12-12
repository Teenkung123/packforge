package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumChunkBufferBridge;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumGenerationCarrier;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumTranslucentMeshAudit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildContext;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.SortBehavior;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.data.PresentTranslucentData;
import net.caffeinemc.mods.sodium.client.util.task.CancellationToken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
public abstract class SodiumChunkBuilderMeshingTaskMixin {

    @Shadow
    @Final
    private SortBehavior sortBehavior;

    @Unique
    private long resourcepackunbounded$buildGeneration;

    @Inject(
        method = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;"
            + "Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;",
        at = @At("HEAD")
    )
    private void resourcepackunbounded$captureGeneration(
        ChunkBuildContext buildContext,
        CancellationToken cancellationToken,
        CallbackInfoReturnable<ChunkBuildOutput> callback
    ) {
        resourcepackunbounded$buildGeneration = SodiumCompatBootstrap.currentRegistry().generation();
    }

    @ModifyExpressionValue(
        method = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;"
            + "Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;",
        at = @At(
            value = "FIELD",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/DefaultTerrainRenderPasses;"
                + "ALL:[Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;",
            opcode = org.objectweb.asm.Opcodes.GETSTATIC
        )
    )
    private TerrainRenderPass[] resourcepackunbounded$finishUsedPasses(
        TerrainRenderPass[] canonicalPasses,
        @Local ChunkBuildBuffers buffers
    ) {
        return SodiumChunkBufferBridge.passesForFinish(buffers);
    }

    @Inject(
        method = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;"
            + "Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;",
        at = @At("RETURN")
    )
    private void resourcepackunbounded$attachGeneration(
        ChunkBuildContext buildContext,
        CancellationToken cancellationToken,
        CallbackInfoReturnable<ChunkBuildOutput> callback
    ) {
        ChunkBuildOutput output = callback.getReturnValue();
        if (output != null) {
            ((SodiumGenerationCarrier) output).resourcepackunbounded$setGeneration(
                resourcepackunbounded$buildGeneration
            );
            if (resourcepackunbounded$buildGeneration
                    == SodiumCompatBootstrap.currentRegistry().generation()) {
                resourcepackunbounded$auditCanonicalTranslucentOutput(output, sortBehavior == SortBehavior.OFF);
            }
        }
    }

    @Unique
    private static void resourcepackunbounded$auditCanonicalTranslucentOutput(
            ChunkBuildOutput output, boolean sortingDisabled
    ) {
        long translucentPassCount = output.meshes.keySet().stream()
                .filter(TerrainRenderPass::isTranslucent)
                .count();
        if (translucentPassCount > 1
                || (translucentPassCount == 1
                && !output.meshes.containsKey(DefaultTerrainRenderPasses.TRANSLUCENT))) {
            String detail = "expected at most one canonical translucent mesh, found "
                    + translucentPassCount;
            SodiumCompatDiagnostics.recordTranslucentBuildMismatch(detail);
            throw new IllegalStateException(detail);
        }

        BuiltSectionMeshParts mesh = output.getMesh(DefaultTerrainRenderPasses.TRANSLUCENT);
        if (mesh == null) {
            return;
        }
        int vertexCount = Arrays.stream(mesh.computeVertexCounts()).sum();
        if ((vertexCount & 3) != 0) {
            String detail = "canonical translucent vertex count is not divisible by four: "
                    + vertexCount;
            SodiumCompatDiagnostics.recordTranslucentBuildMismatch(detail);
            throw new IllegalStateException(detail);
        }
        int meshQuads = vertexCount / 4;
        if (output.translucentData == null && sortingDisabled) {
            // Sodium omits collector/sorting data when terrain sorting is off.
            SodiumCompatDiagnostics.recordUnsortedTranslucentBuildAudit(meshQuads);
            return;
        }
        if (!(output.translucentData instanceof PresentTranslucentData data)) {
            String detail = "canonical translucent mesh has no present translucent data";
            SodiumCompatDiagnostics.recordTranslucentBuildMismatch(detail);
            throw new IllegalStateException(detail);
        }
        int inputQuads = data.getInputQuadCount();
        int indexQuads = data.getIndexQuadCount();
        boolean meshesWereModified = data.meshesWereModified();
        var mismatch = SodiumTranslucentMeshAudit.mismatch(
                inputQuads, meshQuads, indexQuads, meshesWereModified);
        if (mismatch.isPresent()) {
            String detail = mismatch.get();
            SodiumCompatDiagnostics.recordTranslucentBuildMismatch(detail);
            throw new IllegalStateException(detail);
        }
        SodiumCompatDiagnostics.recordTranslucentBuildAudit(
                inputQuads, meshQuads, indexQuads, meshesWereModified);
    }
}
