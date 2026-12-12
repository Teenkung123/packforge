package com.teenkung.packforge.paging.internal.core.control;

/** Signals a cooperative planner cancellation or deadline breach. */
public final class PlanningCancelledException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public PlanningCancelledException(String message) {
        super(message);
    }
}
