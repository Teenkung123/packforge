package com.teenkung.packforge.paging.internal.mc26_3.render;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import java.util.Objects;

public record PageLayerKey(ChunkSectionLayer layer, int pageIndex)
        implements Comparable<PageLayerKey> {

    public PageLayerKey {
        Objects.requireNonNull(layer, "layer");
        if (pageIndex < 0) {
            throw new IllegalArgumentException("pageIndex must not be negative");
        }
    }

    @Override
    public int compareTo(PageLayerKey other) {
        int layerOrder = Integer.compare(layer.ordinal(), other.layer.ordinal());
        return layerOrder != 0 ? layerOrder : Integer.compare(pageIndex, other.pageIndex);
    }
}
