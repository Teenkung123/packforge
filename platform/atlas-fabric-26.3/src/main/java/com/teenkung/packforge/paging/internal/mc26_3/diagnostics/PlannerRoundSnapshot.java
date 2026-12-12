package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

/** Aggregate metrics for one bounded planning correction round. */
public record PlannerRoundSnapshot(int round, int maximumRounds, long packingAttemptCount,
                                   int pageCount, long usedArea, long allocatedArea, double occupancy) {}
