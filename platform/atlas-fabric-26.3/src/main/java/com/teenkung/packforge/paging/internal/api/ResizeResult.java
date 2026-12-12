package com.teenkung.packforge.paging.internal.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Result returned by a {@link FallbackResizeService}.
 */
public record ResizeResult(
        ResourceKey sprite,
        int sheetWidth,
        int sheetHeight,
        int frameWidth,
        int frameHeight,
        int[] argbPixels,
        List<ResizeRequest.AnimationFrame> animationFrames,
        boolean interpolatedFrames,
        Map<String, String> metadata
) {
    public ResizeResult {
        Objects.requireNonNull(sprite, "sprite");
        if (sheetWidth <= 0 || sheetHeight <= 0 || frameWidth <= 0 || frameHeight <= 0) {
            throw new IllegalArgumentException("Sheet and frame dimensions must be positive");
        }
        argbPixels = Objects.requireNonNull(argbPixels, "argbPixels").clone();
        if (argbPixels.length != Math.multiplyExact(sheetWidth, sheetHeight)) {
            throw new IllegalArgumentException("Pixel count does not match result dimensions");
        }
        animationFrames = List.copyOf(Objects.requireNonNull(animationFrames, "animationFrames"));
        metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata"));
    }

    @Override
    public int[] argbPixels() {
        return argbPixels.clone();
    }
}
