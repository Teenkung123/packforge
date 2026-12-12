package com.teenkung.packforge.paging.internal.mc26_3.render;

public record PageDrawRange(
        int pageIndex,
        int firstVertex,
        int vertexCount,
        int indexCount
) {
    public PageDrawRange {
        if (pageIndex < 0 || firstVertex < 0 || vertexCount < 0 || indexCount < 0) {
            throw new IllegalArgumentException("Page draw range values must not be negative");
        }
    }
}
