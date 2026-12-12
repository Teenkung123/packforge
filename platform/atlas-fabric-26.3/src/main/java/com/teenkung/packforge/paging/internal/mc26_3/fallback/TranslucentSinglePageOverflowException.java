package com.teenkung.packforge.paging.internal.mc26_3.fallback;

import com.teenkung.packforge.paging.internal.core.policy.LosslessFailureReason;

import java.util.List;
import java.util.Objects;

/** Strict-lossless failure when required terrain translucency cannot fit page zero. */
public final class TranslucentSinglePageOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public static final String CODE = "LOSSLESS_TRANSLUCENT_SINGLE_PAGE_OVERFLOW";
    private final Metrics metrics;
    private final transient LosslessFailureReason causeReason;

    public TranslucentSinglePageOverflowException(Metrics metrics, LosslessFailureReason causeReason) {
        super(CODE + ": edge=" + metrics.effectivePageEdge() + ", requiredSprites="
                + metrics.requiredSpriteCount() + ", requiredSlotArea=" + metrics.requiredSlotArea()
                + ", availablePageZeroArea=" + metrics.availablePageZeroArea());
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.causeReason = Objects.requireNonNull(causeReason, "causeReason");
    }
    public Metrics metrics() { return metrics; }
    public LosslessFailureReason causeReason() { return causeReason; }

    public record Metrics(int effectivePageEdge, long requiredSpriteCount, long requiredSlotArea,
                          long availablePageZeroArea, long fluidSpriteCount, long fluidSlotArea,
                          long forcedOrPinnedSpriteCount, long forcedOrPinnedSlotArea,
                          long conservativeSpriteCount, long conservativeSlotArea,
                          List<String> largestContributors) implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public Metrics { largestContributors = List.copyOf(largestContributors); }
    }
}
