package com.teenkung.packforge.paging.internal.core.policy;

import java.util.Objects;

/** A legal, immutable next power-of-two scaling transition for one coherence unit. */
public record ScaleStep(ScaleUnit unit, ScaleDecision decision) {
    public ScaleStep { Objects.requireNonNull(unit, "unit"); Objects.requireNonNull(decision, "decision"); }
}
