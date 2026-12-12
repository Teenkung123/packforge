package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.Objects;

/** Structured, user-reportable reason a fixed-quality atlas cannot be packed. */
public record LosslessFailureReason(
        Code code,
        String message,
        int requiredPages,
        int attemptedPages,
        int pageCeiling,
        ResourceKey largestRectangle,
        int largestSlotWidth,
        int largestSlotHeight,
        String largestCoherenceGroup,
        long pinnedSlotArea,
        String packingAttempt
) {
    public LosslessFailureReason {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(packingAttempt, "packingAttempt");
        if (message.isBlank() || requiredPages < 0 || attemptedPages < 0 || pageCeiling <= 0
                || largestSlotWidth < 0 || largestSlotHeight < 0 || pinnedSlotArea < 0) {
            throw new IllegalArgumentException("Invalid lossless failure details");
        }
    }

    public enum Code {
        OVERSIZED_RECTANGLE,
        PINNED_PAGE_ZERO,
        COHERENT_GROUP,
        PAGE_LIMIT,
        BACKEND_CAPABILITY,
        MEMORY_BUDGET
    }

    /** Compatibility name for adapters that phrase this as an effective cap. */
    public int effectiveCeiling() {
        return pageCeiling;
    }
}
