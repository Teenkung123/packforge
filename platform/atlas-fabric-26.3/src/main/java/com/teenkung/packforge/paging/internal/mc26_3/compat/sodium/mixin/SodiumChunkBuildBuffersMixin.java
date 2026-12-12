package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.PagedSodiumTerrainPass;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumChunkBufferBridge;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumPagePassRegistry;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.BakedChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionInfo;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkBuildBuffers.class, remap = false)
public abstract class SodiumChunkBuildBuffersMixin implements SodiumChunkBufferBridge {

    @Unique
    private static final int RESOURCEPACKUNBOUNDED_INITIAL_PAGE_BUFFER_BYTES = 128 * 1024;

    @Shadow
    @Final
    private Reference2ReferenceOpenHashMap<TerrainRenderPass, BakedChunkModelBuilder> builders;

    @Shadow
    @Final
    private ChunkVertexType vertexType;

    @Unique
    private final Set<TerrainRenderPass> resourcepackunbounded$usedPasses =
        Collections.newSetFromMap(new IdentityHashMap<>());

    @Unique
    private SodiumPagePassRegistry resourcepackunbounded$registry;

    @Unique
    private BuiltSectionInfo.Builder resourcepackunbounded$renderData;

    @Unique
    private int resourcepackunbounded$sectionIndex;

    @Inject(
        method = "init(Lnet/caffeinemc/mods/sodium/client/render/chunk/data/BuiltSectionInfo$Builder;I)V",
        at = @At("HEAD")
    )
    private void resourcepackunbounded$captureBuildContext(
        BuiltSectionInfo.Builder renderData,
        int sectionIndex,
        CallbackInfo callback
    ) {
        resourcepackunbounded$registry = SodiumCompatBootstrap.currentRegistry();
        resourcepackunbounded$renderData = renderData;
        resourcepackunbounded$sectionIndex = sectionIndex;
        resourcepackunbounded$usedPasses.clear();
    }

    @Inject(
        method = "get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void resourcepackunbounded$getMaterialBuilder(
        Material material,
        CallbackInfoReturnable<ChunkModelBuilder> callback
    ) {
        callback.setReturnValue(resourcepackunbounded$getOrCreate(material.pass));
    }

    @Inject(
        method = "get(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/buffers/ChunkModelBuilder;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void resourcepackunbounded$getPassBuilder(
        TerrainRenderPass pass,
        CallbackInfoReturnable<ChunkModelBuilder> callback
    ) {
        callback.setReturnValue(resourcepackunbounded$getOrCreate(pass));
    }

    @Inject(
        method = "createMesh(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;IZZ)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/data/BuiltSectionMeshParts;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void resourcepackunbounded$skipAbsentBuilder(
        TerrainRenderPass pass,
        int visibleSlices,
        boolean forceUnassigned,
        boolean sliceReordering,
        CallbackInfoReturnable<BuiltSectionMeshParts> callback
    ) {
        if (!builders.containsKey(pass)) {
            callback.setReturnValue(null);
        }
    }

    @Unique
    private BakedChunkModelBuilder resourcepackunbounded$getOrCreate(TerrainRenderPass pass) {
        if (resourcepackunbounded$registry == null) {
            throw new IllegalStateException("Sodium chunk buffers were used before init");
        }
        if (pass instanceof PagedSodiumTerrainPass pagedPass && pagedPass.semanticPass().isTranslucent()) {
            throw new IllegalStateException("Refusing side-page translucent Sodium builder");
        }
        if (pass.isTranslucent() && pass != net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses.TRANSLUCENT) {
            throw new IllegalStateException("Refusing non-canonical translucent Sodium builder");
        }
        BakedChunkModelBuilder builder = builders.get(pass);
        if (builder == null) {
            if (!(pass instanceof PagedSodiumTerrainPass) || !resourcepackunbounded$registry.owns(pass)) {
                throw new IllegalStateException("Refusing to allocate a builder for an unknown Sodium pass");
            }
            ChunkMeshBufferBuilder[] vertexBuffers = new ChunkMeshBufferBuilder[ModelQuadFacing.COUNT];
            Arrays.setAll(
                vertexBuffers,
                ignored -> new ChunkMeshBufferBuilder(
                    vertexType,
                    RESOURCEPACKUNBOUNDED_INITIAL_PAGE_BUFFER_BYTES
                )
            );
            builder = new BakedChunkModelBuilder(vertexBuffers);
            builder.begin(resourcepackunbounded$renderData, resourcepackunbounded$sectionIndex);
            builders.put(pass, builder);
            SodiumCompatDiagnostics.recordLazyBuilder();
        }
        resourcepackunbounded$usedPasses.add(pass);
        return builder;
    }

    @Override
    public SodiumPagePassRegistry resourcepackunbounded$registry() {
        if (resourcepackunbounded$registry == null) {
            throw new IllegalStateException("Sodium chunk buffers do not have a captured page generation");
        }
        return resourcepackunbounded$registry;
    }

    @Override
    public Set<TerrainRenderPass> resourcepackunbounded$usedPasses() {
        return Collections.unmodifiableSet(resourcepackunbounded$usedPasses);
    }
}
