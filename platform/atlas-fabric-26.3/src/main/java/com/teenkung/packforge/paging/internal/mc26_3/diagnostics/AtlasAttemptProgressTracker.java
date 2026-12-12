package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Lock-free snapshot publisher. Callers publish complete immutable values only. */
public final class AtlasAttemptProgressTracker {
    private final long startedNanos = System.nanoTime();
    private final Instant createdAt = Instant.now();
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicReference<AtlasAttemptProgressSnapshot> snapshot;

    public AtlasAttemptProgressTracker(long attemptId, int expectedFamilies, long before, String mode) {
        snapshot = new AtomicReference<>(new AtlasAttemptProgressSnapshot(attemptId, createdAt, 0,
                "CREATED", "IN_PROGRESS", "", "CREATED", false, expectedFamilies,
                0, 0, 0, 0, 0, before, before, Thread.currentThread().getName(), "",
                false, "", false, mode, 0, createdAt, List.of(),
                new StageTimingSnapshot("CREATED", startedNanos, 0),
                new ResourceOwnershipSnapshot(0, 0, 0, 0, 0, 0, 0)));
    }

    public void transition(String overallState, String health, String family, String stage,
                           boolean windowClosed, int claimed, int decoded, int planned,
                           int uploaded, int committed, long before, long after,
                           String executor, List<FamilyProgressSnapshot> families) {
        long now = System.nanoTime();
        long seq = sequence.incrementAndGet();
        AtlasAttemptProgressSnapshot previous = snapshot.get();
        snapshot.set(new AtlasAttemptProgressSnapshot(previous.attemptId(), createdAt, now - startedNanos,
                overallState, health, family, stage, windowClosed, previous.expectedFamilyCount(),
                claimed, decoded, planned, uploaded, committed, before, after,
                Thread.currentThread().getName(), executor == null ? "" : executor,
                previous.cancellationRequested(), previous.cancellationReason(), previous.shutdownObserved(),
                previous.fallbackOrBypassMode(), seq, Instant.now(), families,
                new StageTimingSnapshot(stage, now, 0), previous.resourceOwnership()));
    }

    public AtlasAttemptProgressSnapshot snapshot() { return snapshot.get(); }
}
