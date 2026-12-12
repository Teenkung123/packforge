package com.teenkung.packforge.paging.internal.mc26_3.atlas;

/** Compact per-family metrics retained after detailed planner decisions are capped. */
public record PagedAtlasMetrics(
        long rawFramePixelArea,
        long slotArea,
        long pinnedSpriteCount,
        long pinnedSlotArea,
        long coherenceUnitCount,
        long eligibleScaleStepCount,
        long packingAttemptCount,
        long packingUsedArea,
        long packingAllocatedArea,
        long selectedScaleStepCount,
        long scaleOperationCount,
        long scaleDurationNanos,
        long plannerDurationNanos,
        long physicalPlanDurationNanos
) {
}
