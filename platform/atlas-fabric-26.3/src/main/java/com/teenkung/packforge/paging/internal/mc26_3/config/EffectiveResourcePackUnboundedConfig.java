package com.teenkung.packforge.paging.internal.mc26_3.config;

import com.teenkung.packforge.paging.internal.core.policy.FidelityPolicy;
import com.teenkung.packforge.paging.internal.core.policy.OptionalMemoryBudget;
import java.util.List;
import java.util.Set;

public record EffectiveResourcePackUnboundedConfig(
        boolean enabled, Targets targets, Pages pages, Quality quality, LossyFallback lossyFallback,
        Blocks blocks, Compatibility compatibility, Diagnostics diagnostics, Performance performance,
        List<String> warnings
) {
    public EffectiveResourcePackUnboundedConfig { warnings = List.copyOf(warnings); }

    /** Compatibility constructor for callers being migrated to the v5 lossy section. */
    public EffectiveResourcePackUnboundedConfig(boolean enabled, Targets targets, Pages pages, Quality quality,
                                                Blocks blocks, Compatibility compatibility, Diagnostics diagnostics,
                                                Performance performance, List<String> warnings) {
        this(enabled, targets, pages, quality, LossyFallback.defaults(), blocks, compatibility, diagnostics, performance, warnings);
    }
    public EffectiveResourcePackUnboundedConfig(boolean enabled, Targets targets, Pages pages, Quality quality,
                                                Blocks blocks, Compatibility compatibility, Diagnostics diagnostics,
                                                List<String> warnings) {
        this(enabled, targets, pages, quality, LossyFallback.defaults(), blocks, compatibility, diagnostics, Performance.defaults(), warnings);
    }

    public record Targets(boolean blocks, boolean items, boolean particles) { }
    public record Pages(int maxPagesPerAtlas, int configuredMaxPageEdge, String memoryBudgetMode,
                        int managedAtlasMemoryBudgetMiB) {
        public int effectiveMaxPageEdge(int hardwareMax) { return configuredMaxPageEdge == 0 ? hardwareMax : Math.min(configuredMaxPageEdge, hardwareMax); }
        public OptionalMemoryBudget memoryBudget() {
            return "explicit".equals(memoryBudgetMode) ? OptionalMemoryBudget.explicit((long) managedAtlasMemoryBudgetMiB * 1024L * 1024L) : OptionalMemoryBudget.driverManaged();
        }
        public boolean requirePowerOfTwoDimensions() { return true; }
        public int packingAttempts() { return 5; }
    }
    public record Quality(FidelityPolicy fidelityPolicy) {
        /** Compatibility bridge; strict planning will stop using these during Phase 3. */
        @Deprecated public String paddingPolicy() { return "reduce_on_pressure"; }
        @Deprecated public int minimumMipLevel() { return 0; }
        @Deprecated public boolean allowSelectiveDownscale() { return fidelityPolicy != FidelityPolicy.STRICT_LOSSLESS; }
        @Deprecated public int minimumSpriteEdge() { return 16; }
        @Deprecated public boolean downscaleOnlyByPowersOfTwo() { return true; }
        @Deprecated public String resampleFilter() { return "area"; }
        @Deprecated public boolean preferPackForgeScaler() { return false; }
    }
    public record LossyFallback(int minimumSpriteEdge, String resampleFilter, boolean scaleOnlyByPowersOfTwo,
                                boolean preserveModelTextureGroups) {
        static LossyFallback defaults() { return new LossyFallback(16, "area", true, true); }
    }
    public record Blocks(boolean enableTerrainPaging, Set<String> additionalPinnedSprites) {
        public Blocks { additionalPinnedSprites = Set.copyOf(additionalPinnedSprites); }
    }
    public record Compatibility(
            String rendererBackend,
            boolean enableSodiumBackend,
            boolean enableIrisBridge
    ) { }
    public record Diagnostics(boolean writeJsonReportAfterReload) { }
    public record Performance(
            int decodeBatchSize,
            int maxDecodeBatchesInFlight,
            int progressHeartbeatSeconds,
            int hardTimeoutSeconds
    ) {
        public static Performance defaults() { return new Performance(0, 0, 5, 0); }
        public int effectiveMaxDecodeBatchesInFlight() { return maxDecodeBatchesInFlight == 0 ? Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() / 2)) : maxDecodeBatchesInFlight; }
        public int effectiveDecodeBatchSize(int totalItems) {
            if (decodeBatchSize > 0) return decodeBatchSize;
            if (totalItems <= 0) return 1;
            int targetBatches = Math.max(1, effectiveMaxDecodeBatchesInFlight() * 4);
            return Math.max(1, Math.min(256, (totalItems + targetBatches - 1) / targetBatches));
        }
        public int plannerMaxCorrectionRounds() { return 8; }
        public int plannerSoftWarningSeconds() { return 5; }
        public int packingTargetOccupancyPermille() { return 920; }
    }
}
