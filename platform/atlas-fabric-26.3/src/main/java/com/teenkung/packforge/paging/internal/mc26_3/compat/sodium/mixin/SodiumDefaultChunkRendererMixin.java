package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.lang.reflect.Field;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes Sodium 0.9.2's prepared-pass table aware of physical page passes. */
@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class SodiumDefaultChunkRendererMixin {

    @Shadow
    @Final
    @Mutable
    private boolean[] shouldDraw;

    @Inject(method = "<init>(Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexType;)V", at = @At("RETURN"))
    private void resourcepackunbounded$resizePreparedPassTables(
        ChunkVertexType vertexType,
        CallbackInfo callback
    ) {
        int passCount = SodiumCompatBootstrap.currentRegistry().storagePassCount();
        shouldDraw = new boolean[passCount];
        resourcepackunbounded$resizeIrisShadowTable(passCount);
    }

    /**
     * Iris adds a private final shadow-pass table to this same target class.
     * It has no accessor or extension API, so resize only that optional array
     * after all mixed-in constructor initializers have run.
     */
    private void resourcepackunbounded$resizeIrisShadowTable(int passCount) {
        for (Field field : DefaultChunkRenderer.class.getDeclaredFields()) {
            if (field.getType() != boolean[].class
                || field.getName().equals("shouldDraw")
                || !field.getName().contains("shouldDraw")) {
                continue;
            }
            try {
                field.setAccessible(true);
                boolean[] values = (boolean[]) field.get(this);
                if (values != null && values.length < passCount) {
                    field.set(this, new boolean[passCount]);
                }
            } catch (ReflectiveOperationException | RuntimeException failure) {
                throw new IllegalStateException(
                    "Could not resize Iris's Sodium prepared-pass table " + field.getName(),
                    failure
                );
            }
        }
    }

    @ModifyExpressionValue(
        method = "prepare(Lnet/caffeinemc/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;"
            + "Lnet/caffeinemc/mods/sodium/client/render/viewport/CameraTransform;Z)V",
        at = @At(
            value = "FIELD",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/DefaultTerrainRenderPasses;"
                + "ALL:[Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;",
            opcode = Opcodes.GETSTATIC
        )
    )
    private TerrainRenderPass[] resourcepackunbounded$preparePhysicalPasses(
        TerrainRenderPass[] canonicalPasses
    ) {
        return SodiumCompatBootstrap.currentRegistry().storagePassesInIndexOrder();
    }

    @WrapOperation(
        method = "render(Lnet/caffeinemc/mods/sodium/client/render/chunk/ChunkRenderMatrices;"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;"
            + "Lnet/caffeinemc/mods/sodium/client/render/viewport/CameraTransform;"
            + "Lnet/caffeinemc/mods/sodium/client/util/FogParameters;Z"
            + "Lcom/mojang/renderpearl/api/commands/RenderPass;"
            + "Lcom/mojang/renderpearl/api/textures/GpuSampler;"
            + "Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"
            + "Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"
            + "Lnet/minecraft/client/renderer/oit/OitStage;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/DefaultTerrainRenderPasses;"
                + "getPassIndex(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)I"
        )
    )
    private int resourcepackunbounded$getPhysicalPassIndex(
        TerrainRenderPass pass,
        Operation<Integer> original
    ) {
        return SodiumCompatBootstrap.currentRegistry().storagePassIndex(pass);
    }
}
