package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import com.teenkung.packforge.paging.internal.mc26_3.render.BackendProbeResult;

/** Binary capability decisions used before optional renderer mixins are enabled. */
public interface OptionalRendererProbe {

    BackendProbeResult sodium(ModCompatibilityState mods);

    BackendProbeResult irisSodium(ModCompatibilityState mods);
}
