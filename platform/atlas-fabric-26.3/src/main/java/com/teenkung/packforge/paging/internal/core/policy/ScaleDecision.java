package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public record ScaleDecision(
        List<ResourceKey> sprites,
        int fromDivisor,
        int toDivisor,
        long texelBenefit,
        double penalty,
        double score,
        SpritePriority priority,
        String reason
) {
    public static final Comparator<ScaleDecision> PREFERRED_ORDER =
            Comparator.<ScaleDecision>comparingInt(decision -> decision.priority().ordinal()).reversed()
                    .thenComparing(Comparator.comparingDouble(ScaleDecision::score).reversed())
                    .thenComparing(Comparator.comparingLong(ScaleDecision::texelBenefit).reversed())
                    .thenComparing(decision -> decision.sprites().getFirst());

    public ScaleDecision {
        sprites = List.copyOf(Objects.requireNonNull(sprites, "sprites")).stream().sorted().toList();
        if (sprites.isEmpty() || fromDivisor <= 0 || toDivisor != fromDivisor * 2
                || texelBenefit <= 0 || !Double.isFinite(penalty) || penalty <= 0
                || !Double.isFinite(score) || score <= 0) {
            throw new IllegalArgumentException("Invalid scale decision");
        }
        Objects.requireNonNull(priority, "priority");
        Objects.requireNonNull(reason, "reason");
    }

    public enum SpritePriority {
        MISSING_TEXTURE(10_000_000.0),
        USER_OR_API_PINNED(1_000_000.0),
        TRANSLUCENT_OR_FLUID(100_000.0),
        ANIMATED(10_000.0),
        ITEM(1_000.0),
        OPAQUE_OR_CUTOUT_BLOCK(100.0),
        PARTICLE(10.0);

        private final double weight;

        SpritePriority(double weight) {
            this.weight = weight;
        }

        public double weight() {
            return weight;
        }
    }
}
