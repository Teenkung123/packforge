package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedCollection;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import org.joml.Matrix4fc;

public final class PagedChunkRenderPlanner {

    public ChunkSectionsToRender prepare(
            List<SectionRenderDispatcher.RenderSection> visibleSections,
            SectionRenderDispatcher dispatcher,
            Matrix4fc modelViewMatrix,
            long fadeDuration,
            boolean respectTranslucentOrder,
            boolean indirect
    ) {
        AtlasPageSnapshot snapshot = AtlasPageRegistry.instance()
                .snapshot(AtlasFamilyRegistry.BLOCKS)
                .orElseThrow(() -> new IllegalStateException("No committed blocks page snapshot"));
        Map<Integer, MutablePage> mutablePages = extract(
                visibleSections,
                dispatcher,
                snapshot,
                fadeDuration,
                respectTranslucentOrder
        );

        int largestIndexCount = mutablePages.values().stream()
                .mapToInt(page -> page.largestIndexCount)
                .max()
                .orElse(0);
        RenderSystem.AutoStorageIndexBuffer autoIndices =
                RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        if (largestIndexCount != 0) {
            autoIndices.requestIndexCount(largestIndexCount);
        }

        Map<Integer, PagedChunkRenderData.PageRenderer> pages = new LinkedHashMap<>();
        mutablePages.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            MutablePage page = entry.getValue();
            ChunkSectionsToRender renderer = indirect
                    ? finishIndirect(page, modelViewMatrix, respectTranslucentOrder)
                    : finishSeparate(page, modelViewMatrix, respectTranslucentOrder);
            pages.put(entry.getKey(), new PagedChunkRenderData.PageRenderer(
                    page.textureView,
                    renderer,
                    page.renderedLayers()
            ));
        });

        GpuTextureView pageZero = Minecraft.getInstance().getTextureManager()
                .getTexture(snapshot.page(0).textureId())
                .getTextureView();
        GpuBufferSlice shellTerrainUniform = RenderSystem.getDynamicUniforms().writeTerrainTransform(
                modelViewMatrix,
                pageZero.getWidth(0),
                pageZero.getHeight(0)
        );
        ChunkSectionsToRender result = new ChunkSectionsToRender.DrawSeparate(
                shellTerrainUniform,
                emptySeparateDraws(),
                0,
                new GpuBufferSlice[0]
        );
        ((PagedChunkSectionsAccess) (Object) result).resourcepackunbounded$setPagedData(
                new PagedChunkRenderData(snapshot.generation(), pages)
        );
        return result;
    }

    private static Map<Integer, MutablePage> extract(
            List<SectionRenderDispatcher.RenderSection> visibleSections,
            SectionRenderDispatcher dispatcher,
            AtlasPageSnapshot snapshot,
            long fadeDuration,
            boolean respectTranslucentOrder
    ) {
        Map<Integer, MutablePage> pages = new HashMap<>();
        long now = Util.getMillis();
        dispatcher.lock();
        try {
            for (SectionRenderDispatcher.RenderSection section : visibleSections) {
                SectionMesh sectionMesh = section.getSectionMesh();
                PagedCompiledSectionMeshAccess paged =
                        sectionMesh instanceof PagedCompiledSectionMeshAccess access ? access : null;
                if (paged != null && paged.resourcepackunbounded$getAtlasGeneration() != snapshot.generation()) {
                    continue;
                }
                BlockPos renderOffset = section.getRenderOrigin();
                for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
                    SectionMesh.SectionDraw draw = sectionMesh.getSectionDraw(layer);
                    SectionRenderDispatcher.RenderSectionBufferSlice slice =
                            dispatcher.getRenderSectionSlice(sectionMesh, layer);
                    if (slice == null || draw == null
                            || draw.hasCustomIndexBuffer() && slice.indexBuffer() == null) {
                        continue;
                    }
                    List<PageDrawRange> ranges = paged == null
                            ? List.of(implicitRange(draw))
                            : paged.resourcepackunbounded$getPageRanges(layer);
                    if (ranges.isEmpty()) {
                        ranges = List.of(implicitRange(draw));
                    }
                    for (PageDrawRange range : ranges) {
                        if (layer.translucent() && range.pageIndex() != 0) {
                            throw new IllegalStateException(
                                    "Translucent range escaped physical page zero"
                            );
                        }
                        MutablePage page = pages.get(range.pageIndex());
                        if (page == null) {
                            GpuTextureView textureView = Minecraft.getInstance().getTextureManager()
                                    .getTexture(snapshot.page(range.pageIndex()).textureId())
                                    .getTextureView();
                            page = new MutablePage(textureView);
                            pages.put(range.pageIndex(), page);
                        }
                        Integer existingSectionIndex = page.sectionIndices.get(section);
                        int sectionInfoIndex;
                        if (existingSectionIndex == null) {
                            sectionInfoIndex = page.sectionInfos.size();
                            page.sectionInfos.add(new DynamicGpuData.ChunkSectionInfo(
                                    renderOffset.getX(),
                                    renderOffset.getY(),
                                    renderOffset.getZ(),
                                    section.getVisibility(now, fadeDuration)
                            ));
                            page.sectionIndices.put(section, sectionInfoIndex);
                        } else {
                            sectionInfoIndex = existingSectionIndex;
                        }
                        addDraw(
                                page,
                                layer,
                                slice,
                                draw,
                                range,
                                sectionInfoIndex,
                                respectTranslucentOrder
                        );
                    }
                }
            }
        } finally {
            dispatcher.unlock();
        }
        return pages;
    }

    private static void addDraw(
            MutablePage page,
            ChunkSectionLayer layer,
            SectionRenderDispatcher.RenderSectionBufferSlice slice,
            SectionMesh.SectionDraw draw,
            PageDrawRange range,
            int sectionInfoIndex,
            boolean respectTranslucentOrder
    ) {
        VertexFormat vertexFormat = layer.pipeline(false).getVertexFormatBinding(0);
        GpuBuffer vertexBuffer = slice.vertexBuffer();
        GpuBuffer indexBuffer = null;
        IndexType indexType = null;
        int firstIndex = 0;
        int indexCount = range.indexCount();
        if (draw.hasCustomIndexBuffer()) {
            indexBuffer = slice.indexBuffer();
            indexType = draw.indexType();
            firstIndex = (int) (slice.indexBufferOffset() / indexType.bytes);
            indexCount = draw.indexCount();
        } else {
            page.largestIndexCount = Math.max(page.largestIndexCount, indexCount);
        }
        int baseVertex = (int) (slice.vertexBufferOffset() / vertexFormat.getVertexSize())
                + range.firstVertex();
        BufferGroupKey groupKey = new BufferGroupKey(vertexBuffer, indexBuffer, indexType);
        MutableDrawGroup group = page.group(
                layer,
                groupKey,
                layer.translucent() && respectTranslucentOrder
        );
        group.draws.add(new DynamicGpuData.IndexedDraw(
                indexCount,
                1,
                firstIndex,
                baseVertex,
                sectionInfoIndex
        ));
    }

    private static ChunkSectionsToRender finishSeparate(
            MutablePage page,
            Matrix4fc modelViewMatrix,
            boolean respectTranslucentOrder
    ) {
        Map<ChunkSectionLayer, List<RenderPass.Draw<GpuBufferSlice[]>>> draws =
                emptySeparateDraws();
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            SequencedCollection<MutableDrawGroup> groups = page.groups.get(layer);
            if (layer.translucent() && respectTranslucentOrder) {
                groups = groups.reversed();
            }
            for (MutableDrawGroup group : groups) {
                SequencedCollection<DynamicGpuData.IndexedDraw> groupDraws = group.draws;
                if (layer.translucent() && respectTranslucentOrder) {
                    groupDraws = groupDraws.reversed();
                }
                for (DynamicGpuData.IndexedDraw draw : groupDraws) {
                    int sectionInfoIndex = draw.baseInstance();
                    draws.get(layer).add(new RenderPass.Draw<>(
                            0,
                            group.vertexBuffer,
                            group.indexBuffer,
                            group.indexType,
                            draw.firstIndex(),
                            draw.indexCount(),
                            draw.baseVertex(),
                            (sectionUbos, uploader) -> uploader.setUniform(
                                    "ChunkSection",
                                    sectionUbos[sectionInfoIndex]
                            )
                    ));
                }
            }
        }
        GpuBufferSlice terrainUniform = terrainUniform(page, modelViewMatrix);
        GpuBufferSlice[] chunkSections = RenderSystem.getDynamicUniforms().writeChunkSections(
                page.sectionInfos.toArray(DynamicGpuData.ChunkSectionInfo[]::new)
        );
        return new ChunkSectionsToRender.DrawSeparate(
                terrainUniform,
                draws,
                page.largestIndexCount,
                chunkSections
        );
    }

    private static ChunkSectionsToRender finishIndirect(
            MutablePage page,
            Matrix4fc modelViewMatrix,
            boolean respectTranslucentOrder
    ) {
        EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> finished =
                new EnumMap<>(ChunkSectionLayer.class);
        List<List<DynamicGpuData.IndexedDraw>> batchedDraws = new ArrayList<>();
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            finished.put(layer, new ArrayList<>());
            SequencedCollection<MutableDrawGroup> groups = page.groups.get(layer);
            if (layer.translucent() && respectTranslucentOrder) {
                groups = groups.reversed();
            }
            for (MutableDrawGroup group : groups) {
                List<DynamicGpuData.IndexedDraw> draws = group.draws;
                if (layer.translucent() && respectTranslucentOrder) {
                    draws = draws.reversed();
                }
                batchedDraws.add(draws);
            }
        }
        GpuBufferSlice[] commands = RenderSystem.getDynamicUniforms()
                .writeChunkSectionCommands(batchedDraws);
        int commandIndex = 0;
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            SequencedCollection<MutableDrawGroup> groups = page.groups.get(layer);
            if (layer.translucent() && respectTranslucentOrder) {
                groups = groups.reversed();
            }
            for (MutableDrawGroup group : groups) {
                finished.get(layer).add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                        group.vertexBuffer.slice(),
                        group.indexBuffer == null ? null : group.indexBuffer.slice(),
                        group.indexType,
                        commands[commandIndex++],
                        group.draws.size()
                ));
            }
        }
        GpuBufferSlice terrainUniform = terrainUniform(page, modelViewMatrix);
        GpuBufferSlice chunkSections = RenderSystem.getDynamicUniforms()
                .writeChunkSectionsInstanced(page.sectionInfos);
        return new ChunkSectionsToRender.DrawIndirect(
                terrainUniform,
                finished,
                page.largestIndexCount,
                chunkSections
        );
    }

    private static GpuBufferSlice terrainUniform(MutablePage page, Matrix4fc modelViewMatrix) {
        return RenderSystem.getDynamicUniforms().writeTerrainTransform(
                modelViewMatrix,
                page.textureView.getWidth(0),
                page.textureView.getHeight(0)
        );
    }

    private static Map<ChunkSectionLayer, List<RenderPass.Draw<GpuBufferSlice[]>>>
    emptySeparateDraws() {
        Map<ChunkSectionLayer, List<RenderPass.Draw<GpuBufferSlice[]>>> draws =
                new EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
            draws.put(layer, new ArrayList<>());
        }
        return draws;
    }

    private static PageDrawRange implicitRange(SectionMesh.SectionDraw draw) {
        int vertices = draw.indexCount() / 6 * 4;
        return new PageDrawRange(0, 0, vertices, draw.indexCount());
    }

    private static final class MutablePage {
        private final GpuTextureView textureView;
        private final EnumMap<ChunkSectionLayer, List<MutableDrawGroup>> groups =
                new EnumMap<>(ChunkSectionLayer.class);
        private final EnumMap<ChunkSectionLayer, Map<BufferGroupKey, MutableDrawGroup>> groupCaches =
                new EnumMap<>(ChunkSectionLayer.class);
        private final List<DynamicGpuData.ChunkSectionInfo> sectionInfos = new ArrayList<>();
        private final Map<SectionRenderDispatcher.RenderSection, Integer> sectionIndices =
                new IdentityHashMap<>();
        private int largestIndexCount;

        private MutablePage(GpuTextureView textureView) {
            this.textureView = textureView;
            for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
                groups.put(layer, new ArrayList<>());
                groupCaches.put(layer, new HashMap<>());
            }
        }

        private MutableDrawGroup group(
                ChunkSectionLayer layer,
                BufferGroupKey key,
                boolean preserveContiguousOrder
        ) {
            List<MutableDrawGroup> layerGroups = groups.get(layer);
            if (preserveContiguousOrder) {
                MutableDrawGroup last = layerGroups.isEmpty() ? null : layerGroups.getLast();
                if (last != null && last.key.equals(key)) {
                    return last;
                }
                MutableDrawGroup group = new MutableDrawGroup(key);
                layerGroups.add(group);
                return group;
            }
            Map<BufferGroupKey, MutableDrawGroup> cache = groupCaches.get(layer);
            MutableDrawGroup group = cache.get(key);
            if (group == null) {
                group = new MutableDrawGroup(key);
                cache.put(key, group);
                layerGroups.add(group);
            }
            return group;
        }

        private Set<ChunkSectionLayer> renderedLayers() {
            EnumSet<ChunkSectionLayer> rendered = EnumSet.noneOf(ChunkSectionLayer.class);
            groups.forEach((layer, layerGroups) -> {
                if (!layerGroups.isEmpty()) {
                    rendered.add(layer);
                }
            });
            return rendered;
        }
    }

    private static final class MutableDrawGroup {
        private final BufferGroupKey key;
        private final GpuBuffer vertexBuffer;
        private final GpuBuffer indexBuffer;
        private final IndexType indexType;
        private final List<DynamicGpuData.IndexedDraw> draws = new ArrayList<>();

        private MutableDrawGroup(BufferGroupKey key) {
            this.key = key;
            this.vertexBuffer = key.vertexBuffer;
            this.indexBuffer = key.indexBuffer;
            this.indexType = key.indexType;
        }
    }

    private static final class BufferGroupKey {
        private final GpuBuffer vertexBuffer;
        private final GpuBuffer indexBuffer;
        private final IndexType indexType;

        private BufferGroupKey(
                GpuBuffer vertexBuffer,
                GpuBuffer indexBuffer,
                IndexType indexType
        ) {
            this.vertexBuffer = vertexBuffer;
            this.indexBuffer = indexBuffer;
            this.indexType = indexType;
        }

        @Override
        public boolean equals(Object value) {
            return value instanceof BufferGroupKey other
                    && vertexBuffer == other.vertexBuffer
                    && indexBuffer == other.indexBuffer
                    && indexType == other.indexType;
        }

        @Override
        public int hashCode() {
            int hash = 31 * 173 + System.identityHashCode(vertexBuffer);
            hash = 31 * hash + System.identityHashCode(indexBuffer);
            return 31 * hash + System.identityHashCode(indexType);
        }
    }
}
