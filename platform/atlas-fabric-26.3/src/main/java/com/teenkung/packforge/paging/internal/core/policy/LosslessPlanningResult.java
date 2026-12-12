package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.core.packing.PackingResult;

import java.util.Objects;
import java.util.Optional;

/** Result of fixed-quality planning. A success never contains scale decisions. */
public record LosslessPlanningResult(
        PackingResult packingResult,
        LosslessFailureReason failure,
        int packingAttempts,
        long estimatedBytes
) {
    public LosslessPlanningResult {
        Objects.requireNonNull(packingResult, "packingResult");
        if (packingAttempts <= 0 || estimatedBytes < 0) {
            throw new IllegalArgumentException("Invalid lossless planning result");
        }
        if (failure == null && !packingResult.successful()) {
            throw new IllegalArgumentException("A successful lossless plan requires successful packing");
        }
    }

    public static LosslessPlanningResult success(PackingResult result, int attempts, long estimatedBytes) {
        return new LosslessPlanningResult(result, null, attempts, estimatedBytes);
    }

    public static LosslessPlanningResult failure(
            PackingResult result, LosslessFailureReason failure, int attempts
    ) {
        return new LosslessPlanningResult(result, Objects.requireNonNull(failure, "failure"), attempts, 0L);
    }

    public boolean successful() {
        return failure == null;
    }

    public Optional<LosslessFailureReason> failureReason() {
        return Optional.ofNullable(failure);
    }
}
