package com.teenkung.packforge.paging.internal.core.policy;

/** Observable quality state of one physical atlas family or committed generation. */
public enum FidelityState {
    LOSSLESS,
    FILTERING_REDUCED,
    MIP_REDUCED,
    PADDING_REDUCED,
    SOURCE_SCALED;

    public boolean lossless() {
        return this == LOSSLESS;
    }

    public static FidelityState worst(FidelityState first, FidelityState second) {
        return first.ordinal() >= second.ordinal() ? first : second;
    }
}
