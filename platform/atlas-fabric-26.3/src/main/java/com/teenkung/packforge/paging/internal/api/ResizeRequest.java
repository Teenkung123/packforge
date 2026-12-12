package com.teenkung.packforge.paging.internal.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Fully loader-neutral resize request. Pixel data uses row-major ARGB values.
 */
public record ResizeRequest(
        AtlasFamilyKey family,
        ResourceKey sprite,
        int sheetWidth,
        int sheetHeight,
        int frameWidth,
        int frameHeight,
        int targetSheetWidth,
        int targetSheetHeight,
        int[] argbPixels,
        List<AnimationFrame> animationFrames,
        boolean interpolatedFrames,
        Map<String, String> metadata
) {
    public ResizeRequest {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(sprite, "sprite");
        requirePositive(sheetWidth, "sheetWidth");
        requirePositive(sheetHeight, "sheetHeight");
        requirePositive(frameWidth, "frameWidth");
        requirePositive(frameHeight, "frameHeight");
        requirePositive(targetSheetWidth, "targetSheetWidth");
        requirePositive(targetSheetHeight, "targetSheetHeight");
        if (sheetWidth % frameWidth != 0 || sheetHeight % frameHeight != 0) {
            throw new IllegalArgumentException("Frame dimensions must divide the animation sheet");
        }
        if (targetSheetWidth > sheetWidth || targetSheetHeight > sheetHeight) {
            throw new IllegalArgumentException("Fallback providers may not upscale sprites");
        }
        if ((long) targetSheetWidth * sheetHeight != (long) targetSheetHeight * sheetWidth) {
            throw new IllegalArgumentException("Target dimensions must preserve sheet aspect ratio");
        }
        argbPixels = Objects.requireNonNull(argbPixels, "argbPixels").clone();
        if (argbPixels.length != Math.multiplyExact(sheetWidth, sheetHeight)) {
            throw new IllegalArgumentException("Pixel count does not match sheet dimensions");
        }
        animationFrames = List.copyOf(Objects.requireNonNull(animationFrames, "animationFrames"));
        metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata"));
    }

    @Override
    public int[] argbPixels() {
        return argbPixels.clone();
    }

    public int scaleDivisor() {
        if (sheetWidth % targetSheetWidth != 0 || sheetHeight % targetSheetHeight != 0) {
            return -1;
        }
        int divisor = sheetWidth / targetSheetWidth;
        return divisor == sheetHeight / targetSheetHeight ? divisor : -1;
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    public record AnimationFrame(int index, int time) {
        public AnimationFrame {
            if (index < 0) {
                throw new IllegalArgumentException("Frame index must not be negative");
            }
            if (time <= 0) {
                throw new IllegalArgumentException("Frame time must be positive");
            }
        }
    }
}
