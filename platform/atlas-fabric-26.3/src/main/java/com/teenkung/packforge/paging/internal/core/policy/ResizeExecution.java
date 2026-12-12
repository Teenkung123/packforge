package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResizeRequest;
import com.teenkung.packforge.paging.internal.api.ResizeResult;

import java.util.Objects;

/**
 * Defines the exact ownership boundary for replacement contents: the decoded
 * source is closed once whether provider resize, validation, or fallback fails.
 */
public final class ResizeExecution {

    private ResizeExecution() {
    }

    public static ResizeResult resizeAndClose(
            FallbackServiceSelector selector,
            ResizeRequest request,
            AutoCloseable decodedSource
    ) throws Exception {
        Objects.requireNonNull(selector, "selector");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(decodedSource, "decodedSource");
        try (decodedSource) {
            return selector.resize(request);
        }
    }
}
