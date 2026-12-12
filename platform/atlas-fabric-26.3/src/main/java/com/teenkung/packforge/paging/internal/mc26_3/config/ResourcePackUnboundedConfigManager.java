package com.teenkung.packforge.paging.internal.mc26_3.config;

import com.teenkung.packforge.paging.internal.core.policy.FidelityPolicy;
import java.util.List;
import java.util.Set;

/** Internal block-only policy. Limit each generation to 128 MiB of estimated RGBA atlas storage. This does not measure available GPU memory. */
public final class ResourcePackUnboundedConfigManager {
    public static EffectiveResourcePackUnboundedConfig load() {
        return new EffectiveResourcePackUnboundedConfig(true,
                new EffectiveResourcePackUnboundedConfig.Targets(true, false, false),
                new EffectiveResourcePackUnboundedConfig.Pages(0, 0, "explicit", 128),
                new EffectiveResourcePackUnboundedConfig.Quality(FidelityPolicy.STRICT_LOSSLESS),
                new EffectiveResourcePackUnboundedConfig.Blocks(true, Set.of("minecraft:block/stone")),
                new EffectiveResourcePackUnboundedConfig.Compatibility("auto", true, false),
                new EffectiveResourcePackUnboundedConfig.Diagnostics(false), List.of());
    }
    private ResourcePackUnboundedConfigManager() {}
}
