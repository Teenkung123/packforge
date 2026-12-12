package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.core.packing.AtlasPageShape;

import java.util.Objects;

public record PageBudget(
        int maximumPageEdge,
        int maximumPages,
        long globalAtlasMemoryBudgetBytes,
        boolean requirePowerOfTwoDimensions,
        int packingAttempts,
        int perOverflowPageReservationWidth,
        int perOverflowPageReservationHeight,
        AtlasPageShape pageShape
) {
    public PageBudget(
            int maximumPageEdge,
            int maximumPages,
            long globalAtlasMemoryBudgetBytes,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts
    ) {
        this(maximumPageEdge, maximumPages, globalAtlasMemoryBudgetBytes,
                requirePowerOfTwoDimensions, packingAttempts, 0, 0,
                AtlasPageShape.TRIMMED_RECTANGULAR);
    }

    public PageBudget(
            int maximumPageEdge,
            int maximumPages,
            long globalAtlasMemoryBudgetBytes,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts,
            AtlasPageShape pageShape
    ) {
        this(maximumPageEdge, maximumPages, globalAtlasMemoryBudgetBytes,
                requirePowerOfTwoDimensions, packingAttempts, 0, 0, pageShape);
    }

    public PageBudget(
            int maximumPageEdge,
            int maximumPages,
            long globalAtlasMemoryBudgetBytes,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts,
            int perOverflowPageReservationWidth,
            int perOverflowPageReservationHeight
    ) {
        this(maximumPageEdge, maximumPages, globalAtlasMemoryBudgetBytes,
                requirePowerOfTwoDimensions, packingAttempts,
                perOverflowPageReservationWidth, perOverflowPageReservationHeight,
                AtlasPageShape.TRIMMED_RECTANGULAR);
    }

    public PageBudget {
        Objects.requireNonNull(pageShape, "pageShape");
        if (maximumPageEdge <= 0 || maximumPages <= 0
                || globalAtlasMemoryBudgetBytes <= 0 || packingAttempts <= 0
                || perOverflowPageReservationWidth < 0
                || perOverflowPageReservationHeight < 0
                || perOverflowPageReservationWidth > maximumPageEdge
                || perOverflowPageReservationHeight > maximumPageEdge) {
            throw new IllegalArgumentException("Page budget values must be positive");
        }
    }

    public static PageBudget ofMiB(
            int maximumPageEdge,
            int maximumPages,
            long memoryMiB,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts
    ) {
        if (memoryMiB <= 0 || memoryMiB > Long.MAX_VALUE / (1024L * 1024L)) {
            throw new IllegalArgumentException("Invalid MiB budget");
        }
        return new PageBudget(maximumPageEdge, maximumPages, memoryMiB * 1024L * 1024L,
                requirePowerOfTwoDimensions, packingAttempts, 0, 0,
                AtlasPageShape.TRIMMED_RECTANGULAR);
    }

    public static PageBudget ofMiB(
            int maximumPageEdge,
            int maximumPages,
            long memoryMiB,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts,
            AtlasPageShape pageShape
    ) {
        if (memoryMiB <= 0 || memoryMiB > Long.MAX_VALUE / (1024L * 1024L)) {
            throw new IllegalArgumentException("Invalid MiB budget");
        }
        return new PageBudget(maximumPageEdge, maximumPages, memoryMiB * 1024L * 1024L,
                requirePowerOfTwoDimensions, packingAttempts, 0, 0, pageShape);
    }
}
