package com.teenkung.packforge.paging.internal.core.packing;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public record PageLayout(int pageIndex, int width, int height, List<Placement> placements) {
    public PageLayout {
        if (pageIndex < 0 || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Invalid page dimensions");
        }
        placements = List.copyOf(Objects.requireNonNull(placements, "placements")).stream()
                .sorted(Comparator.comparing(Placement::id))
                .toList();
        for (Placement placement : placements) {
            if (placement.pageIndex() != pageIndex || placement.right() > width || placement.bottom() > height) {
                throw new IllegalArgumentException("Placement lies outside its page");
            }
        }
    }

    public long texelArea() {
        return (long) width * height;
    }
}
