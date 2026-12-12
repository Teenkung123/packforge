package com.teenkung.packforge.paging.internal.core.control;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Loader-neutral cooperative cancellation, deadline, and operation-budget control. */
public final class PlanningControl {
    private static final long UNLIMITED = Long.MAX_VALUE;

    private final long startedNanos;
    private final long attemptDeadlineNanos;
    private final long familyDeadlineNanos;
    private final AtomicLong remainingOperations;
    private final AtomicBoolean cancelled;
    private final AtomicReference<String> cancellationReason;

    public PlanningControl(Duration attemptTimeout, Duration familyTimeout, long operationBudget) {
        this.startedNanos = System.nanoTime();
        this.attemptDeadlineNanos = deadline(startedNanos, attemptTimeout);
        this.familyDeadlineNanos = deadline(startedNanos, familyTimeout);
        this.remainingOperations = new AtomicLong(operationBudget <= 0 ? UNLIMITED : operationBudget);
        this.cancelled = new AtomicBoolean();
        this.cancellationReason = new AtomicReference<>();
    }

    private PlanningControl(
            long attemptDeadlineNanos,
            Duration familyTimeout,
            AtomicLong remainingOperations,
            AtomicBoolean cancelled,
            AtomicReference<String> cancellationReason
    ) {
        this.startedNanos = System.nanoTime();
        this.attemptDeadlineNanos = attemptDeadlineNanos;
        this.familyDeadlineNanos = deadline(startedNanos, familyTimeout);
        this.remainingOperations = remainingOperations;
        this.cancelled = cancelled;
        this.cancellationReason = cancellationReason;
    }

    public static PlanningControl unlimited() {
        return new PlanningControl(Duration.ZERO, Duration.ZERO, 0);
    }

    public void cancel(String reason) {
        cancellationReason.compareAndSet(null, Objects.requireNonNull(reason, "reason"));
        cancelled.set(true);
    }

    public void checkCancelled() {
        if (cancelled.get()) {
            throw new PlanningCancelledException(cancellationReason.get());
        }
    }

    public void checkDeadline() {
        checkCancelled();
        if (System.nanoTime() >= attemptDeadlineNanos || System.nanoTime() >= familyDeadlineNanos) {
            cancel("Planning deadline exceeded");
            throw new PlanningCancelledException(cancellationReason.get());
        }
    }

    public void consumeOperations(long amount) {
        if (amount < 0) throw new IllegalArgumentException("amount must not be negative");
        checkDeadline();
        if (remainingOperations.get() == UNLIMITED) return;
        if (remainingOperations.addAndGet(-amount) < 0) {
            cancel("Planning operation budget exceeded");
            throw new PlanningCancelledException(cancellationReason.get());
        }
    }

    public long elapsedNanos() { return System.nanoTime() - startedNanos; }
    public boolean cancellationRequested() { return cancelled.get(); }
    public String cancellationReason() { return cancellationReason.get(); }

    /**
     * Returns the cooperative control shared by the enclosing reload attempt.
     * Callers deliberately share this instance so one failed batch stops all
     * outstanding planning work before resources are released.
     */
    public PlanningControl shared() { return this; }

    /**
     * Starts a family-local deadline while retaining the attempt deadline,
     * cancellation signal, and operation budget.
     */
    public PlanningControl forFamily(Duration timeout) {
        return new PlanningControl(
                attemptDeadlineNanos,
                timeout,
                remainingOperations,
                cancelled,
                cancellationReason
        );
    }

    private static long deadline(long startNanos, Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        return timeout.isZero() || timeout.isNegative() ? Long.MAX_VALUE
                : Math.addExact(startNanos, timeout.toNanos());
    }
}
