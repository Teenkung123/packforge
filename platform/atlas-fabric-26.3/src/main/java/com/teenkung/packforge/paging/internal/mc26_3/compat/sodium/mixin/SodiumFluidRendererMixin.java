package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAudit;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime;
import com.teenkung.packforge.paging.internal.mc26_3.render.FluidPageZeroSafety;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.fabric.render.FluidRendererImpl;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sodium's Fabric fluid path bypasses BlockRenderer. Validate the exact baked
 * fluid model immediately before Sodium selects its chunk builder; tessellation
 * and Fabric's FluidRenderHandler remain untouched.
 */
@Mixin(FluidRendererImpl.class)
abstract class SodiumFluidRendererMixin {

    @Shadow
    @Final
    private FluidStateModelSet fluidStates;

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildBuffers;"
                            + "get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)"
                            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;",
                    shift = At.Shift.BEFORE
            )
    )
    private void resourcepackunbounded$validateCanonicalFluidModel(
            LevelSlice level,
            BlockState blockState,
            FluidState fluidState,
            BlockPos blockPos,
            BlockPos modelOffset,
            TranslucentGeometryCollector collector,
            ChunkBuildBuffers buffers,
            CallbackInfo callback
    ) {
        FluidModel model = fluidStates.get(fluidState);
        try {
            FluidPageZeroSafety.requirePageZero(model);
            SodiumCompatDiagnostics.recordFluidModelValidation();
            TerrainRouteAuditRuntime.recordFluidModel(
                    TerrainRouteAudit.RouteStage.MODEL_MATERIAL_BAKED,
                    model,
                    "Sodium FluidRendererImpl selected baked fluid model"
            );
            TerrainRouteAuditRuntime.recordFluidModel(
                    TerrainRouteAudit.RouteStage.BUILDER_SELECTED,
                    model,
                    "canonical ChunkBuildBuffers material selected"
            );
        } catch (RuntimeException failure) {
            SodiumCompatDiagnostics.recordFailure("Sodium fluid canonical-page validation", failure);
            throw failure;
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void resourcepackunbounded$recordCompletedFluidEmission(
            LevelSlice level,
            BlockState blockState,
            FluidState fluidState,
            BlockPos blockPos,
            BlockPos modelOffset,
            TranslucentGeometryCollector collector,
            ChunkBuildBuffers buffers,
            CallbackInfo callback
    ) {
        TerrainRouteAuditRuntime.recordFluidModel(
                TerrainRouteAudit.RouteStage.QUAD_EMITTED,
                fluidStates.get(fluidState),
                "Sodium FluidRendererImpl completed"
        );
    }
}
