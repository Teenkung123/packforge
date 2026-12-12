package com.teenkung.packforge.paging.internal.core.packing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Candidate generation shared by strict and fallback uniform-square planning. */
public final class AtlasPageSizing {

    private AtlasPageSizing() {
    }

    public static List<Integer> uniformSquareEdges(
            Collection<RectangleSpec> rectangles,
            int maximumEdge,
            int maximumPages,
            int alignment,
            int overflowReservationWidth,
            int overflowReservationHeight
    ) {
        Objects.requireNonNull(rectangles, "rectangles");
        if (maximumEdge <= 0 || maximumPages <= 0 || alignment <= 0
                || overflowReservationWidth < 0 || overflowReservationHeight < 0) {
            throw new IllegalArgumentException("Square page bounds must be positive");
        }

        long totalArea = 0;
        long pinnedArea = 0;
        long largestGroupArea = 0;
        int lowerBound = alignment;
        Map<String, GroupFacts> groups = new LinkedHashMap<>();
        for (RectangleSpec rectangle : rectangles) {
            totalArea = Math.addExact(totalArea, rectangle.slotArea());
            lowerBound = Math.max(lowerBound, Math.max(rectangle.slotWidth(), rectangle.slotHeight()));
            lowerBound = Math.max(lowerBound, rectangle.alignment());
            if (rectangle.pinnedToPageZero() && rectangle.coherenceGroup() == null) {
                pinnedArea = Math.addExact(pinnedArea, rectangle.slotArea());
            }
            if (rectangle.coherenceGroup() != null) {
                groups.compute(rectangle.coherenceGroup(), (ignored, facts) -> {
                    long area = rectangle.slotArea();
                    return facts == null
                            ? new GroupFacts(area, rectangle.pinnedToPageZero())
                            : new GroupFacts(Math.addExact(facts.area(), area),
                            facts.pinned() || rectangle.pinnedToPageZero());
                });
            }
        }
        for (GroupFacts group : groups.values()) {
            largestGroupArea = Math.max(largestGroupArea, group.area());
            if (group.pinned()) {
                pinnedArea = Math.addExact(pinnedArea, group.area());
            }
        }
        lowerBound = Math.max(lowerBound, Math.max(overflowReservationWidth, overflowReservationHeight));
        lowerBound = Math.max(lowerBound, ceilSquareRoot(pinnedArea));
        lowerBound = Math.max(lowerBound, ceilSquareRoot(largestGroupArea));

        int maximumPowerOfTwoEdge = Integer.highestOneBit(maximumEdge);
        if (lowerBound > maximumPowerOfTwoEdge) {
            return List.of();
        }
        int firstEdge = ceilingPowerOfTwo(lowerBound);
        List<Integer> edges = new ArrayList<>();
        for (int edge = firstEdge; edge > 0 && edge <= maximumPowerOfTwoEdge; edge <<= 1) {
            long pageArea = Math.multiplyExact((long) edge, edge);
            long reservedArea = overflowReservationWidth == 0 || overflowReservationHeight == 0
                    ? 0 : Math.multiplyExact((long) overflowReservationWidth, overflowReservationHeight);
            long capacity = pageArea;
            if (maximumPages > 1) {
                capacity = Math.addExact(capacity,
                        Math.multiplyExact(pageArea - reservedArea, maximumPages - 1L));
            }
            if (totalArea <= capacity) {
                edges.add(edge);
            }
            if (edge > maximumPowerOfTwoEdge / 2) {
                break;
            }
        }
        return List.copyOf(edges);
    }

    private static int ceilingPowerOfTwo(int value) {
        if (value <= 1) {
            return 1;
        }
        int highest = Integer.highestOneBit(value - 1);
        if (highest > 1 << 30) {
            throw new ArithmeticException("Square page edge exceeds integer range");
        }
        return highest << 1;
    }

    private static int ceilSquareRoot(long area) {
        if (area <= 1) {
            return (int) area;
        }
        long root = (long) Math.sqrt(area);
        while (root < area / root + (area % root == 0 ? 0 : 1)) {
            root++;
        }
        return Math.toIntExact(root);
    }

    private record GroupFacts(long area, boolean pinned) {
    }
}
