package com.teenkung.packforge.paging.internal.mc26_3.fallback;

import com.teenkung.packforge.paging.internal.core.policy.LosslessFailureReason;

import java.util.Objects;

/** A strict-lossless plan could not be represented within an explicit safety boundary. */
public final class AtlasLosslessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient LosslessFailureReason reason;

    public AtlasLosslessException(String family, LosslessFailureReason reason) {
        super(family + ": " + Objects.requireNonNull(reason, "reason").message()
                + " [" + reason.code() + ", requiredPages=" + reason.requiredPages()
                + ", attemptedPages=" + reason.attemptedPages()
                + ", ceiling=" + reason.effectiveCeiling()
                + ", largest=" + reason.largestRectangle()
                + " " + reason.largestSlotWidth() + "x" + reason.largestSlotHeight()
                + ", largestGroup=" + reason.largestCoherenceGroup()
                + ", pinnedSlotArea=" + reason.pinnedSlotArea()
                + ", packingAttempt=" + reason.packingAttempt() + "]");
        this.reason = reason;
    }

    public LosslessFailureReason reason() {
        return reason;
    }
}
