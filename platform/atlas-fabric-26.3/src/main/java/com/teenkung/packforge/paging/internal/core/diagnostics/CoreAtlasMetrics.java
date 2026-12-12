package com.teenkung.packforge.paging.internal.core.diagnostics;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.core.policy.QualityProfile;
import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable core metrics suitable for API summaries and JSON serialization.
 */
public record CoreAtlasMetrics(
        AtlasFamilyKey family,
        long generation,
        boolean configuredOwner,
        boolean activePaged,
        boolean fallbackApplied,
        int spriteCount,
        int pageCount,
        long allocatedBytes,
        QualityProfile effectiveQuality,
        Map<ResourceKey, Integer> pageAssignments,
        List<ScaleDecision> scaleDecisions,
        Duration planningTime
) {
    public CoreAtlasMetrics {
        Objects.requireNonNull(family, "family");
        if (generation <= 0 || spriteCount < 0 || pageCount < 0 || allocatedBytes < 0) {
            throw new IllegalArgumentException("Invalid metric counts");
        }
        Objects.requireNonNull(effectiveQuality, "effectiveQuality");
        pageAssignments = Map.copyOf(Objects.requireNonNull(pageAssignments, "pageAssignments"));
        scaleDecisions = List.copyOf(Objects.requireNonNull(scaleDecisions, "scaleDecisions"));
        Objects.requireNonNull(planningTime, "planningTime");
        if (planningTime.isNegative()) {
            throw new IllegalArgumentException("planningTime must not be negative");
        }
        if (activePaged != (pageCount > 1)) {
            throw new IllegalArgumentException("activePaged must match pageCount");
        }
    }
}
