package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import java.time.Instant;
import java.util.List;

/** Immutable, serialization-safe view of one reload attempt. */
public record AtlasAttemptProgressSnapshot(
        long attemptId,
        Instant createdAt,
        long elapsedNanos,
        String overallState,
        String health,
        String activeFamily,
        String activeStage,
        boolean interceptionWindowClosed,
        int expectedFamilyCount,
        int claimedFamilyCount,
        int decodedFamilyCount,
        int plannedFamilyCount,
        int uploadedFamilyCount,
        int committedFamilyCount,
        long committedGenerationBefore,
        long committedGenerationAfter,
        String threadName,
        String executorIdentity,
        boolean cancellationRequested,
        String cancellationReason,
        boolean shutdownObserved,
        String fallbackOrBypassMode,
        long lastProgressSequence,
        Instant lastProgressAt,
        List<FamilyProgressSnapshot> families,
        StageTimingSnapshot activeStageTiming,
        ResourceOwnershipSnapshot resourceOwnership
) {
    public AtlasAttemptProgressSnapshot {
        families = List.copyOf(families);
    }
}
