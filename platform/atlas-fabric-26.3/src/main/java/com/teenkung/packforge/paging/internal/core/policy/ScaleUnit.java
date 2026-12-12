package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.core.policy.FallbackPlanner.SpriteCandidate;
import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision.SpritePriority;

import java.util.List;
import java.util.Objects;

/** Immutable coherent scaling unit, constructed once for a planner invocation. */
public record ScaleUnit(String id, List<SpriteCandidate> candidates, boolean pinned, SpritePriority priority) {
    public ScaleUnit {
        Objects.requireNonNull(id, "id");
        candidates = List.copyOf(candidates);
        if (candidates.isEmpty()) throw new IllegalArgumentException("Scale unit must not be empty");
        Objects.requireNonNull(priority, "priority");
    }
    public List<ResourceKey> sprites() { return candidates.stream().map(candidate -> candidate.rectangle().id()).toList(); }
}
