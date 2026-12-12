package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class PagedSectionCompiler {

    private final boolean ambientOcclusion;
    private final boolean cutoutLeaves;
    private final BlockStateModelSet blockModelSet;
    private final FluidStateModelSet fluidModelSet;
    private final BlockColors blockColors;
    private final PagedMeshAssembler meshAssembler = new PagedMeshAssembler();

    public PagedSectionCompiler(
            boolean ambientOcclusion,
            boolean cutoutLeaves,
            BlockStateModelSet blockModelSet,
            FluidStateModelSet fluidModelSet,
            BlockColors blockColors
    ) {
        this.ambientOcclusion = ambientOcclusion;
        this.cutoutLeaves = cutoutLeaves;
        this.blockModelSet = blockModelSet;
        this.fluidModelSet = fluidModelSet;
        this.blockColors = blockColors;
    }

    public SectionCompiler.Results compile(
            SectionPos sectionPos,
            RenderSectionRegion region,
            VertexSorting vertexSorting,
            SectionBufferBuilderPack builders
    ) {
        SectionCompiler.Results results = new SectionCompiler.Results();
        BlockPos minPos = sectionPos.origin();
        BlockPos maxPos = minPos.offset(15, 15, 15);
        VisGraph visGraph = new VisGraph();
        BlockModelLighter.enableCaching();
        try {
            ModelBlockRenderer blockRenderer =
                    new ModelBlockRenderer(ambientOcclusion, true, blockColors);
            FluidRenderer fluidRenderer = new FluidRenderer(fluidModelSet);
            Map<PageLayerKey, BufferBuilder> started = new TreeMap<>();
            BlockQuadOutput quadOutput = (x, y, z, quad, instance) -> {
                ChunkSectionLayer layer = quad.materialInfo().layer();
                int page = physicalPage(quad.materialInfo().sprite().atlasLocation(), layer);
                getOrBegin(started, builders, new PageLayerKey(layer, page))
                        .putBlockBakedQuad(x, y, z, quad, instance);
            };
            BlockQuadOutput opaqueQuadOutput = (x, y, z, quad, instance) -> {
                int page = physicalPage(
                        quad.materialInfo().sprite().atlasLocation(),
                        ChunkSectionLayer.SOLID
                );
                getOrBegin(started, builders, new PageLayerKey(ChunkSectionLayer.SOLID, page))
                        .putBlockBakedQuad(x, y, z, quad, instance);
            };
            FluidRenderer.Output fluidOutput = layer ->
                    getOrBegin(started, builders, new PageLayerKey(layer, 0));

            for (BlockPos blockPos : BlockPos.betweenClosed(minPos, maxPos)) {
                BlockState blockState = region.getBlockState(blockPos);
                if (blockState.isAir()) {
                    continue;
                }
                try {
                    if (blockState.isSolidRender()) {
                        visGraph.setOpaque(blockPos);
                    }
                    if (blockState.hasBlockEntity()) {
                        BlockEntity blockEntity = region.getBlockEntity(blockPos);
                        if (blockEntity != null) {
                            results.blockEntities.add(blockEntity);
                        }
                    }
                    FluidState fluidState = blockState.getFluidState();
                    if (!fluidState.isEmpty()) {
                        FluidPageZeroSafety.requirePageZero(fluidModelSet.get(fluidState));
                        fluidRenderer.tesselate(region, blockPos, fluidOutput, blockState, fluidState);
                    }
                    if (blockState.getRenderShape() == RenderShape.MODEL) {
                        blockRenderer.tesselateBlock(
                                ModelBlockRenderer.forceOpaque(cutoutLeaves, blockState)
                                        ? opaqueQuadOutput
                                        : quadOutput,
                                SectionPos.sectionRelative(blockPos.getX()),
                                SectionPos.sectionRelative(blockPos.getY()),
                                SectionPos.sectionRelative(blockPos.getZ()),
                                region,
                                blockPos,
                                blockState,
                                blockModelSet.get(blockState),
                                blockState.getSeed(blockPos)
                        );
                    }
                } catch (Throwable failure) {
                    CrashReport report = CrashReport.forThrowable(
                            failure,
                            "Tesselating block in world"
                    );
                    CrashReportCategory category = report.addCategory("Block being tesselated");
                    CrashReportCategory.populateBlockDetails(category, region, blockPos, blockState);
                    throw new ReportedException(report);
                }
            }
            finishLayers(results, started, builders, vertexSorting);
            results.visibilitySet = visGraph.resolve();
            return results;
        } finally {
            BlockModelLighter.clearCache();
        }
    }

    private void finishLayers(
            SectionCompiler.Results results,
            Map<PageLayerKey, BufferBuilder> started,
            SectionBufferBuilderPack builders,
            VertexSorting vertexSorting
    ) {
        Map<ChunkSectionLayer, List<PagedMeshAssembler.PageMesh>> pageMeshes =
                new EnumMap<>(ChunkSectionLayer.class);
        for (Map.Entry<PageLayerKey, BufferBuilder> entry : started.entrySet()) {
            MeshData mesh = entry.getValue().build();
            if (mesh != null) {
                pageMeshes.computeIfAbsent(entry.getKey().layer(), ignored -> new ArrayList<>())
                        .add(new PagedMeshAssembler.PageMesh(entry.getKey().pageIndex(), mesh));
            }
        }
        Map<ChunkSectionLayer, List<PageDrawRange>> ranges =
                new EnumMap<>(ChunkSectionLayer.class);
        for (Map.Entry<ChunkSectionLayer, List<PagedMeshAssembler.PageMesh>> entry
                : pageMeshes.entrySet()) {
            ChunkSectionLayer layer = entry.getKey();
            List<PagedMeshAssembler.PageMesh> meshes = entry.getValue();
            if (layer == ChunkSectionLayer.TRANSLUCENT) {
                if (meshes.size() != 1 || meshes.getFirst().pageIndex() != 0) {
                    meshes.forEach(page -> page.mesh().close());
                    throw new IllegalStateException(
                            "Translucent terrain escaped physical page zero"
                    );
                }
                MeshData mesh = meshes.getFirst().mesh();
                results.transparencyState = mesh.sortQuads(builders.buffer(layer), vertexSorting);
                results.renderedLayers.put(layer, mesh);
                ranges.put(layer, List.of(new PageDrawRange(
                        0,
                        0,
                        mesh.drawState().vertexCount(),
                        mesh.drawState().indexCount()
                )));
                continue;
            }
            PagedMeshAssembler.Assembly assembly = meshAssembler.assemble(meshes);
            results.renderedLayers.put(layer, assembly.mesh());
            ranges.put(layer, assembly.ranges());
        }
        ((PagedSectionResultsAccess) (Object) results).resourcepackunbounded$setPageMetadata(
                ranges,
                VanillaTerrainRuntime.generation()
        );
    }

    private static BufferBuilder getOrBegin(
            Map<PageLayerKey, BufferBuilder> started,
            SectionBufferBuilderPack buffers,
            PageLayerKey key
    ) {
        return started.computeIfAbsent(key, ignored -> {
            ByteBufferBuilder buffer = ((PageAwareSectionBufferBuilderPack) buffers)
                    .resourcepackunbounded$getBuffer(key.layer(), key.pageIndex());
            return new BufferBuilder(buffer, PrimitiveTopology.QUADS, key.layer().vertexFormat());
        });
    }

    private static int physicalPage(
            net.minecraft.resources.Identifier textureId,
            ChunkSectionLayer layer
    ) {
        int page = com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry.instance()
                .pageIndexOf(textureId);
        page = Math.max(0, page);
        if (layer == ChunkSectionLayer.TRANSLUCENT && page != 0) {
            throw new IllegalStateException("Translucent terrain sprite resolved to page " + page);
        }
        return page;
    }
}
