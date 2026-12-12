package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import java.util.OptionalInt;

/**
 * Explicit, non-persistent JVM-only atlas cap for exercising page splitting on
 * hardware with a large texture limit. It is intentionally absent from user config.
 */
public final class DebugAtlasLimit {

    public static final String PROPERTY = "resourcepackunbounded.debug.maxAtlasSize";
    public static final String VRAM_BUDGET_PROPERTY = "resourcepackunbounded.debug.vramBudgetMiB";
    private static final int MINIMUM_EDGE = 256;
    private static final long MEBIBYTE = 1024L * 1024L;
    private static final int MINIMUM_BUDGET_MIB = 16;

    private DebugAtlasLimit() {
    }

    public static Resolution resolve(int hardwareMaximumEdge, String configuredValue) {
        if (hardwareMaximumEdge <= 0) {
            throw new IllegalArgumentException("hardwareMaximumEdge must be positive");
        }
        OptionalInt requested = parse(configuredValue);
        if (requested.isEmpty()) {
            return new Resolution(hardwareMaximumEdge, false, configuredValue != null && !configuredValue.isBlank());
        }
        int effective = Math.min(hardwareMaximumEdge, requested.getAsInt());
        return new Resolution(effective, effective < hardwareMaximumEdge, false);
    }

    public static MemoryResolution resolveMemoryBudget(long configuredBytes, String configuredValue) {
        if (configuredBytes < 0) {
            throw new IllegalArgumentException("configuredBytes must not be negative");
        }
        OptionalInt requestedMiB = parseMemoryMiB(configuredValue);
        if (requestedMiB.isEmpty()) {
            return new MemoryResolution(
                    configuredBytes,
                    false,
                    configuredValue != null && !configuredValue.isBlank()
            );
        }
        long requestedBytes = requestedMiB.getAsInt() * MEBIBYTE;
        // Zero means driver-managed: the JVM flag then supplies the complete temporary budget.
        long effective = configuredBytes == 0 ? requestedBytes : Math.min(configuredBytes, requestedBytes);
        return new MemoryResolution(effective, effective != configuredBytes, false);
    }

    static Integer requestedEdge(String value) {
        OptionalInt parsed = parse(value);
        return parsed.isPresent() ? parsed.getAsInt() : null;
    }

    static Long requestedMemoryBytes(String value) {
        OptionalInt parsed = parseMemoryMiB(value);
        return parsed.isPresent() ? parsed.getAsInt() * MEBIBYTE : null;
    }

    private static OptionalInt parse(String configuredValue) {
        if (configuredValue == null || configuredValue.isBlank()) {
            return OptionalInt.empty();
        }
        try {
            int edge = Integer.parseInt(configuredValue.trim());
            if (edge < MINIMUM_EDGE || Integer.bitCount(edge) != 1) {
                return OptionalInt.empty();
            }
            return OptionalInt.of(edge);
        } catch (NumberFormatException ignored) {
            return OptionalInt.empty();
        }
    }

    private static OptionalInt parseMemoryMiB(String configuredValue) {
        if (configuredValue == null || configuredValue.isBlank()) {
            return OptionalInt.empty();
        }
        try {
            int mebibytes = Integer.parseInt(configuredValue.trim());
            return mebibytes < MINIMUM_BUDGET_MIB ? OptionalInt.empty() : OptionalInt.of(mebibytes);
        } catch (NumberFormatException ignored) {
            return OptionalInt.empty();
        }
    }

    public record Resolution(int maximumEdge, boolean applied, boolean invalid) {
    }

    public record MemoryResolution(long bytes, boolean applied, boolean invalid) {
    }
}
