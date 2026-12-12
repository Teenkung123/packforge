package com.teenkung.packforge.paging.internal.core.policy;

/** User-selected quality contract for atlas planning. */
public enum FidelityPolicy {
    STRICT_LOSSLESS,
    BALANCED,
    SURVIVAL;

    public static FidelityPolicy parse(String value) {
        if (value == null) return STRICT_LOSSLESS;
        return switch (value) {
            case "strict_lossless" -> STRICT_LOSSLESS;
            case "balanced" -> BALANCED;
            case "survival" -> SURVIVAL;
            default -> STRICT_LOSSLESS;
        };
    }

    public String configValue() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
