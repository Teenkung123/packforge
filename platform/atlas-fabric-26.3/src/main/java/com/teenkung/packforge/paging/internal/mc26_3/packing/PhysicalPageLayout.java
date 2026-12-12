package com.teenkung.packforge.paging.internal.mc26_3.packing;

import com.teenkung.packforge.paging.internal.core.packing.PageLayout;

import java.util.Objects;

public record PhysicalPageLayout(
        PageLayout packedLayout,
        int width,
        int height,
        int missingX,
        int missingY,
        boolean pageLocalMissingReserved
) {
    public PhysicalPageLayout {
        Objects.requireNonNull(packedLayout, "packedLayout");
        if (width <= 0 || height <= 0 || missingX < 0 || missingY < 0) {
            throw new IllegalArgumentException("Invalid physical page layout");
        }
    }
}
