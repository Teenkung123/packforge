package com.teenkung.packforge.paging.internal.core.policy;

import java.util.OptionalLong;

/** A managed-atlas budget which is either explicitly bounded or driver managed. */
public record OptionalMemoryBudget(OptionalLong explicitBytes) {
    public OptionalMemoryBudget {
        explicitBytes = explicitBytes == null ? OptionalLong.empty() : explicitBytes;
        if (explicitBytes.isPresent() && explicitBytes.getAsLong() <= 0) {
            throw new IllegalArgumentException("explicitBytes must be positive");
        }
    }

    public static OptionalMemoryBudget driverManaged() { return new OptionalMemoryBudget(OptionalLong.empty()); }
    public static OptionalMemoryBudget explicit(long bytes) { return new OptionalMemoryBudget(OptionalLong.of(bytes)); }
    public boolean driverManagedMode() { return explicitBytes.isEmpty(); }
}
