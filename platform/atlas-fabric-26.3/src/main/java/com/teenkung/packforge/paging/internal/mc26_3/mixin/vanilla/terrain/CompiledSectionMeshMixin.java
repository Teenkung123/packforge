package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.terrain;

import com.teenkung.packforge.paging.internal.mc26_3.render.PageDrawRange;
import com.teenkung.packforge.paging.internal.mc26_3.render.PagedCompiledSectionMeshAccess;
import com.teenkung.packforge.paging.internal.mc26_3.render.PagedSectionResultsAccess;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements PagedCompiledSectionMeshAccess {

    @Unique
    private Map<ChunkSectionLayer, List<PageDrawRange>> resourcepackunbounded$pageRanges = Map.of();

    @Unique
    private long resourcepackunbounded$atlasGeneration = -1;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void resourcepackunbounded$copyPageMetadata(
            TranslucencyPointOfView pointOfView,
            SectionCompiler.Results results,
            long compileTaskStartTimeNs,
            CallbackInfo callback
    ) {
        PagedSectionResultsAccess source = (PagedSectionResultsAccess) (Object) results;
        Map<ChunkSectionLayer, List<PageDrawRange>> copy = new EnumMap<>(ChunkSectionLayer.class);
        source.resourcepackunbounded$getPageRanges()
                .forEach((layer, ranges) -> copy.put(layer, List.copyOf(ranges)));
        resourcepackunbounded$pageRanges = Map.copyOf(copy);
        resourcepackunbounded$atlasGeneration = source.resourcepackunbounded$getAtlasGeneration();
    }

    @Override
    public List<PageDrawRange> resourcepackunbounded$getPageRanges(ChunkSectionLayer layer) {
        return resourcepackunbounded$pageRanges.getOrDefault(layer, List.of());
    }

    @Override
    public long resourcepackunbounded$getAtlasGeneration() {
        return resourcepackunbounded$atlasGeneration;
    }
}
