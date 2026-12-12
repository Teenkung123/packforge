package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.util.Map;

public record ModCompatibilityState(
    Map<String, String> versions,
    boolean developmentEnvironment,
    boolean rendererReplacementDetected
) {

    public ModCompatibilityState {
        versions = Map.copyOf(versions);
    }

    public boolean loaded(String modId) {
        return versions.containsKey(modId);
    }

    public String version(String modId) {
        return versions.get(modId);
    }
}
