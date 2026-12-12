package com.teenkung.packforge.paging.internal.mc26_3.render;

import java.util.Objects;

public record BackendProbeResult(boolean supported, String detail) {
    public BackendProbeResult {
        Objects.requireNonNull(detail, "detail");
    }

    public static BackendProbeResult supported(String detail) {
        return new BackendProbeResult(true, detail);
    }

    public static BackendProbeResult unsupported(String detail) {
        return new BackendProbeResult(false, detail);
    }
}
