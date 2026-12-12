package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumPagePassRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
public abstract class SodiumWorldRendererMixin {

    @Shadow
    public abstract void reload();

    @Shadow
    public abstract void renderLayer(
        ChunkRenderMatrices matrices,
        TerrainRenderPass pass,
        double x,
        double y,
        double z,
        FogParameters fogParameters,
        GpuSampler terrainSampler,
        RenderPass renderPass,
        OitStage stage
    );

    @Shadow
    private FogParameters lastFogParameters;

    @Inject(
        method = "setupTerrain(Lnet/minecraft/client/Camera;"
            + "Lnet/caffeinemc/mods/sodium/client/render/viewport/Viewport;"
            + "Lnet/caffeinemc/mods/sodium/client/util/FogParameters;ZZLorg/joml/Matrix4f;)V",
        at = @At("HEAD")
    )
    private void resourcepackunbounded$consumeManagedActivation(
        Camera camera,
        Viewport viewport,
        FogParameters fogParameters,
        boolean spectator,
        boolean updateChunksImmediately,
        org.joml.Matrix4f projectionMatrix,
        CallbackInfo callback
    ) {
        RuntimeHookAudit.record("sodiumManagedReloadHook");
        if (!SodiumCompatBootstrap.beginManagedReload()) {
            return;
        }
        try {
            reload();
        } catch (RuntimeException failure) {
            SodiumCompatBootstrap.onManagedReloadFailure(failure);
            throw failure;
        }
    }

    @Inject(method = "reload()V", at = @At("HEAD"))
    private void resourcepackunbounded$observeManagedReloadStart(CallbackInfo callback) {
        SodiumCompatBootstrap.onManagedReloadHead();
    }

    @Inject(method = "reload()V", at = @At("RETURN"))
    private void resourcepackunbounded$acknowledgeManagedReload(CallbackInfo callback) {
        SodiumCompatBootstrap.onManagedReloadReturn();
    }

    @Inject(
        method = "drawChunkLayer(Lcom/mojang/renderpearl/api/commands/RenderPass;"
            + "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayerGroup;"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/ChunkRenderMatrices;DDD"
            + "Lcom/mojang/renderpearl/api/textures/GpuSampler;"
            + "Lnet/minecraft/client/renderer/oit/OitStage;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void resourcepackunbounded$drawPagePasses(
        RenderPass renderPass,
        ChunkSectionLayerGroup group,
        ChunkRenderMatrices matrices,
        double x,
        double y,
        double z,
        GpuSampler terrainSampler,
        OitStage stage,
        CallbackInfo callback
    ) {
        SodiumPagePassRegistry registry = SodiumCompatBootstrap.currentRegistry();
        if (group == ChunkSectionLayerGroup.TRANSLUCENT) {
            SodiumCompatDiagnostics.recordCanonicalTranslucentPassthrough();
        }
        if (registry.pageCount() == 1) {
            return;
        }
        if (group != ChunkSectionLayerGroup.OPAQUE) {
            return;
        }
        java.util.List<TerrainRenderPass> passes = registry.activeOpaquePassesInDrawOrder();

        try {
            for (TerrainRenderPass pass : passes) {
                renderLayer(
                    matrices,
                    pass,
                    x,
                    y,
                    z,
                    lastFogParameters,
                    terrainSampler,
                    renderPass,
                    stage
                );
            }
        } catch (RuntimeException failure) {
            SodiumCompatDiagnostics.recordFailure(group + " page draw", failure);
            throw failure;
        }
        callback.cancel();
    }
}
