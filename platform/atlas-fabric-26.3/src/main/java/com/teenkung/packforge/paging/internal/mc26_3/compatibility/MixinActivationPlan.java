package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.util.List;

public record MixinActivationPlan(
    boolean common,
    boolean vanillaTerrain,
    boolean sodium,
    boolean iris,
    boolean forceSinglePageBlocks,
    String terrainBackend,
    List<String> diagnostics
) {

    public MixinActivationPlan {
        diagnostics = List.copyOf(diagnostics);
    }

    public boolean shouldApply(String mixinClassName) {
        if (mixinClassName.contains(".compat.sodium.mixin.")) {
            return sodium;
        }
        if (mixinClassName.contains(".compat.iris.mixin.")) {
            return iris;
        }
        if (mixinClassName.contains(".mixin.vanilla.terrain.")) {
            return vanillaTerrain;
        }
        return common;
    }
}
