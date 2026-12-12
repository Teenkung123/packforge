package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.util.Map;
import java.util.Objects;

public record EarlyCompatibilitySnapshot(
    Map<String, String> modVersions,
    boolean developmentEnvironment,
    boolean rendererReplacementDetected,
    MixinActivationPlan activationPlan
) {

    public EarlyCompatibilitySnapshot {
        modVersions = Map.copyOf(modVersions);
        Objects.requireNonNull(activationPlan, "activationPlan");
    }

    public boolean matches(ModCompatibilityState current) {
        return developmentEnvironment == current.developmentEnvironment()
            && rendererReplacementDetected == current.rendererReplacementDetected()
            && modVersions.equals(current.versions());
    }
}
