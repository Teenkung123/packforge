package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class VanillaTerrainPageGrouper {

    public GroupedRanges group(long generation, List<GeometrySlice> slices) {
        if (generation != AtlasPageRegistry.instance().generation()) {
            throw new IllegalStateException("Refusing to group stale terrain geometry");
        }
        Map<ChunkSectionLayer, Map<Integer, List<GeometrySlice>>> grouped =
                new EnumMap<>(ChunkSectionLayer.class);
        for (GeometrySlice slice : slices) {
            int page = AtlasPageRegistry.instance().pageIndexOf(slice.textureId());
            if (page < 0) {
                page = 0;
            }
            if (slice.layer() == ChunkSectionLayer.TRANSLUCENT && page != 0) {
                throw new IllegalStateException("Translucent terrain must remain on physical page zero");
            }
            grouped.computeIfAbsent(slice.layer(), ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(page, ignored -> new ArrayList<>())
                    .add(slice);
        }
        Map<ChunkSectionLayer, List<PageDrawRange>> ranges = new EnumMap<>(ChunkSectionLayer.class);
        grouped.forEach((layer, byPage) -> {
            int firstVertex = 0;
            List<PageDrawRange> layerRanges = new ArrayList<>();
            for (Map.Entry<Integer, List<GeometrySlice>> entry : byPage.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey()).toList()) {
                int vertices = entry.getValue().stream().mapToInt(GeometrySlice::vertexCount).sum();
                int indices = entry.getValue().stream().mapToInt(GeometrySlice::indexCount).sum();
                layerRanges.add(new PageDrawRange(entry.getKey(), firstVertex, vertices, indices));
                firstVertex += vertices;
            }
            ranges.put(layer, List.copyOf(layerRanges));
        });
        return new GroupedRanges(generation, ranges);
    }

    public record GeometrySlice(
            ChunkSectionLayer layer,
            Identifier textureId,
            int vertexCount,
            int indexCount
    ) {
        public GeometrySlice {
            if (vertexCount < 0 || indexCount < 0) {
                throw new IllegalArgumentException("Geometry counts must not be negative");
            }
        }
    }

    public record GroupedRanges(
            long generation,
            Map<ChunkSectionLayer, List<PageDrawRange>> ranges
    ) {
        public GroupedRanges {
            Map<ChunkSectionLayer, List<PageDrawRange>> copy = new EnumMap<>(ChunkSectionLayer.class);
            ranges.forEach((layer, value) -> copy.put(layer, List.copyOf(value)));
            ranges = Map.copyOf(copy);
        }
    }
}
