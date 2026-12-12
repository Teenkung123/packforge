package com.teenkung.packforge.paging.internal.core.lifecycle;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Monotonic reload identity used to reject stale async work.
 */
public record GenerationToken(long generation, String packFingerprint)
        implements Comparable<GenerationToken> {

    private static final AtomicLong NEXT_GENERATION = new AtomicLong();

    public GenerationToken {
        if (generation <= 0) {
            throw new IllegalArgumentException("generation must be positive");
        }
        Objects.requireNonNull(packFingerprint, "packFingerprint");
        if (packFingerprint.isBlank()) {
            throw new IllegalArgumentException("packFingerprint must not be blank");
        }
    }

    public static GenerationToken next(String packFingerprint) {
        return new GenerationToken(NEXT_GENERATION.incrementAndGet(), packFingerprint);
    }

    public boolean isNewerThan(GenerationToken other) {
        return other == null || generation > other.generation;
    }

    @Override
    public int compareTo(GenerationToken other) {
        return Long.compare(generation, other.generation);
    }
}
