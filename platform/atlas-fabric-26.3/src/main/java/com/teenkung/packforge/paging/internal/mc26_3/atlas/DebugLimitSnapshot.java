package com.teenkung.packforge.paging.internal.mc26_3.atlas;

/** JVM debug overrides resolved exactly once for a reload attempt. */
public record DebugLimitSnapshot(
        int hardwareMaximumTextureEdge,
        String rawRequestedMaximumEdge,
        Integer requestedMaximumEdge,
        int effectiveMaximumTextureEdge,
        boolean edgeOverrideApplied,
        boolean edgeOverrideInvalid,
        long configuredAtlasMemoryBudgetBytes,
        String rawRequestedMemoryBudgetMiB,
        Long requestedMemoryBudgetBytes,
        long effectiveAtlasMemoryBudgetBytes,
        boolean memoryOverrideApplied,
        boolean memoryOverrideInvalid
) {
    public static DebugLimitSnapshot capture(int hardwareEdge, long configuredMemoryBytes) {
        String rawEdge = System.getProperty(DebugAtlasLimit.PROPERTY);
        String rawMemory = System.getProperty(DebugAtlasLimit.VRAM_BUDGET_PROPERTY);
        DebugAtlasLimit.Resolution edge = DebugAtlasLimit.resolve(hardwareEdge, rawEdge);
        DebugAtlasLimit.MemoryResolution memory = DebugAtlasLimit.resolveMemoryBudget(configuredMemoryBytes, rawMemory);
        return new DebugLimitSnapshot(
                hardwareEdge, rawEdge, DebugAtlasLimit.requestedEdge(rawEdge), edge.maximumEdge(), edge.applied(), edge.invalid(),
                configuredMemoryBytes, rawMemory, DebugAtlasLimit.requestedMemoryBytes(rawMemory), memory.bytes(), memory.applied(), memory.invalid()
        );
    }
}
