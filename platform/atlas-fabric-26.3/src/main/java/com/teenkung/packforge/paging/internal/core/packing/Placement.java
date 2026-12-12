package com.teenkung.packforge.paging.internal.core.packing;

import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.Objects;

public record Placement(
        ResourceKey id,
        int pageIndex,
        int x,
        int y,
        int slotWidth,
        int slotHeight,
        int contentWidth,
        int contentHeight,
        int padding,
        int alignment
) {
    public Placement {
        Objects.requireNonNull(id, "id");
        if (pageIndex < 0 || x < 0 || y < 0 || slotWidth <= 0 || slotHeight <= 0
                || contentWidth <= 0 || contentHeight <= 0 || padding < 0 || alignment <= 0) {
            throw new IllegalArgumentException("Invalid placement");
        }
        if (x % alignment != 0 || y % alignment != 0
                || slotWidth % alignment != 0 || slotHeight % alignment != 0) {
            throw new IllegalArgumentException("Placement is not mip aligned");
        }
    }

    public int innerX() {
        return x + padding;
    }

    public int innerY() {
        return y + padding;
    }

    public int right() {
        return x + slotWidth;
    }

    public int bottom() {
        return y + slotHeight;
    }
}
