package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.lwjgl.system.MemoryUtil;

public final class PagedMeshAssembler {

    public Assembly assemble(List<PageMesh> input) {
        if (input.isEmpty()) {
            throw new IllegalArgumentException("Cannot assemble an empty page mesh list");
        }
        List<PageMesh> pages = input.stream()
                .sorted(Comparator.comparingInt(PageMesh::pageIndex))
                .toList();
        if (pages.size() == 1) {
            MeshData only = pages.getFirst().mesh();
            return new Assembly(
                    only,
                    List.of(new PageDrawRange(
                            pages.getFirst().pageIndex(),
                            0,
                            only.drawState().vertexCount(),
                            only.drawState().indexCount()
                    ))
            );
        }

        MeshData.DrawState first = pages.getFirst().mesh().drawState();
        int totalBytes = 0;
        int totalVertices = 0;
        int totalIndices = 0;
        List<PageDrawRange> ranges = new ArrayList<>();
        for (PageMesh page : pages) {
            MeshData.DrawState state = page.mesh().drawState();
            if (!state.format().equals(first.format())
                    || state.primitiveTopology() != PrimitiveTopology.QUADS) {
                throw new IllegalArgumentException("Page meshes must use one QUADS vertex format");
            }
            ByteBuffer vertices = page.mesh().vertexBuffer();
            totalBytes = Math.addExact(totalBytes, vertices.remaining());
            ranges.add(new PageDrawRange(
                    page.pageIndex(),
                    totalVertices,
                    state.vertexCount(),
                    state.indexCount()
            ));
            totalVertices = Math.addExact(totalVertices, state.vertexCount());
            totalIndices = Math.addExact(totalIndices, state.indexCount());
        }

        ByteBufferBuilder owner = ByteBufferBuilder.exactlySized(totalBytes);
        boolean success = false;
        try {
            long destination = owner.reserve(totalBytes);
            long offset = 0;
            for (PageMesh page : pages) {
                ByteBuffer source = page.mesh().vertexBuffer();
                int bytes = source.remaining();
                MemoryUtil.memCopy(MemoryUtil.memAddress(source), destination + offset, bytes);
                offset += bytes;
            }
            ByteBufferBuilder.Result result = owner.build();
            if (result == null) {
                throw new IllegalStateException(
                        "Exact-size aggregate mesh unexpectedly produced no data"
                );
            }
            MeshData.DrawState aggregateState = new MeshData.DrawState(
                    first.format(),
                    totalVertices,
                    totalIndices,
                    PrimitiveTopology.QUADS,
                    IndexType.least(totalVertices)
            );
            success = true;
            return new Assembly(new OwnedMeshData(result, aggregateState, owner), ranges);
        } finally {
            pages.forEach(page -> page.mesh().close());
            if (!success) {
                owner.close();
            }
        }
    }

    public record PageMesh(int pageIndex, MeshData mesh) {
        public PageMesh {
            if (pageIndex < 0) {
                throw new IllegalArgumentException("pageIndex must not be negative");
            }
        }
    }

    public record Assembly(MeshData mesh, List<PageDrawRange> ranges) {
        public Assembly {
            ranges = List.copyOf(ranges);
        }
    }
}
