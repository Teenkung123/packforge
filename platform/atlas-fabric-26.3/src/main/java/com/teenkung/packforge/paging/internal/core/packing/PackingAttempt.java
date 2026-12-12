package com.teenkung.packforge.paging.internal.core.packing;

import java.util.Objects;

public record PackingAttempt(
        SortOrder sortOrder,
        Heuristic heuristic,
        PackingResult result
) {
    public PackingAttempt {
        Objects.requireNonNull(sortOrder, "sortOrder");
        Objects.requireNonNull(heuristic, "heuristic");
        Objects.requireNonNull(result, "result");
    }

    public String id() {
        return sortOrder.name().toLowerCase() + '-' + heuristic.name().toLowerCase();
    }

    public enum SortOrder {
        MAX_SIDE,
        AREA,
        HEIGHT,
        WIDTH,
        PINNED_GROUP_AREA
    }

    public enum Heuristic {
        BEST_SHORT_SIDE_FIT,
        BEST_AREA_FIT,
        BOTTOM_LEFT
    }
}
