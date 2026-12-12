package com.teenkung.packforge.paging.internal.core.policy;

/** Compact immutable planner instrumentation suitable for progress/report assertions. */
public record PlannerMetrics(long elapsedNanos, int packCalls, int correctionRounds, int selectedScaleSteps) { }
