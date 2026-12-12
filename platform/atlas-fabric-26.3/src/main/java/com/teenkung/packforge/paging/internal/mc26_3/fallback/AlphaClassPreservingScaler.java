package com.teenkung.packforge.paging.internal.mc26_3.fallback;

import com.mojang.blaze3d.platform.NativeImage;

/** Alpha classification and post-resize normalization for sprite images. */
public final class AlphaClassPreservingScaler {

    private AlphaClassPreservingScaler() {
    }

    public static AlphaClass classify(NativeImage image) {
        return classify(image, 0, 0, image.getWidth(), image.getHeight());
    }

    public static AlphaClass classify(NativeImage image, int startX, int startY, int width, int height) {
        boolean transparent = false;
        for (int y = startY; y < startY + height; y++) {
            for (int x = startX; x < startX + width; x++) {
                int alpha = alpha(image.getPixel(x, y));
                if (alpha == 255) {
                    continue;
                }
                if (alpha == 0) {
                    transparent = true;
                    continue;
                }
                return AlphaClass.TRANSLUCENT;
            }
        }
        return transparent ? AlphaClass.CUTOUT : AlphaClass.OPAQUE;
    }

    /**
     * NativeImage resize is allowed to filter colour values, but it must not
     * change the render semantic selected before planning.
     */
    public static void restoreAlphaClass(NativeImage image, AlphaClass alphaClass) {
        if (alphaClass == AlphaClass.TRANSLUCENT) {
            return;
        }
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getPixel(x, y);
                int normalizedAlpha = alphaClass == AlphaClass.OPAQUE
                        ? 255
                        : (alpha(color) >= 128 ? 255 : 0);
                image.setPixel(x, y, withAlpha(color, normalizedAlpha));
            }
        }
    }

    /**
     * Resizes one animation frame in isolation. Non-opaque colors are filtered
     * in premultiplied-alpha space, then restored without sampling neighboring
     * animation frames.
     */
    public static void scaleFrame(
            NativeImage source,
            int sourceX,
            int sourceY,
            int sourceWidth,
            int sourceHeight,
            NativeImage target,
            AlphaClass alphaClass,
            ResampleFilter filter
    ) {
        int sourceOpaquePixels = 0;
        try (NativeImage prepared = new NativeImage(source.format(), sourceWidth, sourceHeight, false)) {
            for (int y = 0; y < sourceHeight; y++) {
                for (int x = 0; x < sourceWidth; x++) {
                    int color = source.getPixel(sourceX + x, sourceY + y);
                    if (alpha(color) == 255) {
                        sourceOpaquePixels++;
                    }
                    prepared.setPixel(x, y, alphaClass == AlphaClass.OPAQUE ? color : premultiply(color));
                }
            }
            resize(prepared, target, filter);
        }

        if (alphaClass == AlphaClass.OPAQUE) {
            restoreAlphaClass(target, alphaClass);
        } else if (alphaClass == AlphaClass.CUTOUT) {
            restoreCutoutCoverage(target, sourceOpaquePixels, sourceWidth * sourceHeight);
            validateCutoutCoverage(target, sourceOpaquePixels);
        } else {
            unpremultiply(target, false, 0, 0);
        }
    }

    public static void scaleFrame(NativeImage source, int sourceX, int sourceY, int sourceWidth, int sourceHeight,
                                  NativeImage target, AlphaClass alphaClass) {
        scaleFrame(source, sourceX, sourceY, sourceWidth, sourceHeight, target, alphaClass, ResampleFilter.LINEAR);
    }

    private static void resize(NativeImage source, NativeImage target, ResampleFilter filter) {
        for (int targetY = 0; targetY < target.getHeight(); targetY++) {
            for (int targetX = 0; targetX < target.getWidth(); targetX++) {
                double sourceX = ((targetX + 0.5D) * source.getWidth() / target.getWidth()) - 0.5D;
                double sourceY = ((targetY + 0.5D) * source.getHeight() / target.getHeight()) - 0.5D;
                target.setPixel(targetX, targetY, switch (filter) {
                    case NEAREST -> nearest(source, sourceX, sourceY);
                    case LINEAR, BILINEAR -> bilinear(source, sourceX, sourceY);
                    case AREA -> area(source, targetX, targetY, target.getWidth(), target.getHeight());
                });
            }
        }
    }

    private static int nearest(NativeImage image, double x, double y) {
        return image.getPixel(clamp((int) Math.floor(x + 0.5D), image.getWidth()),
                clamp((int) Math.floor(y + 0.5D), image.getHeight()));
    }

    private static int bilinear(NativeImage image, double x, double y) {
        int x0 = clamp((int) Math.floor(x), image.getWidth());
        int y0 = clamp((int) Math.floor(y), image.getHeight());
        int x1 = clamp(x0 + 1, image.getWidth());
        int y1 = clamp(y0 + 1, image.getHeight());
        double horizontal = x - Math.floor(x);
        double vertical = y - Math.floor(y);
        return blend(blend(image.getPixel(x0, y0), image.getPixel(x1, y0), horizontal),
                blend(image.getPixel(x0, y1), image.getPixel(x1, y1), horizontal), vertical);
    }

    private static int area(NativeImage image, int targetX, int targetY, int targetWidth, int targetHeight) {
        int startX = targetX * image.getWidth() / targetWidth;
        int endX = Math.max(startX + 1, (targetX + 1) * image.getWidth() / targetWidth);
        int startY = targetY * image.getHeight() / targetHeight;
        int endY = Math.max(startY + 1, (targetY + 1) * image.getHeight() / targetHeight);
        long alpha = 0;
        long red = 0;
        long green = 0;
        long blue = 0;
        int samples = 0;
        for (int y = startY; y < Math.min(endY, image.getHeight()); y++) {
            for (int x = startX; x < Math.min(endX, image.getWidth()); x++) {
                int color = image.getPixel(x, y);
                alpha += alpha(color);
                red += (color >>> 16) & 0xFF;
                green += (color >>> 8) & 0xFF;
                blue += color & 0xFF;
                samples++;
            }
        }
        return ((int) Math.round((double) alpha / samples) << 24)
                | ((int) Math.round((double) red / samples) << 16)
                | ((int) Math.round((double) green / samples) << 8)
                | (int) Math.round((double) blue / samples);
    }

    private static int blend(int first, int second, double amount) {
        int alpha = (int) Math.round(alpha(first) + (alpha(second) - alpha(first)) * amount);
        int red = (int) Math.round(((first >>> 16) & 0xFF) + (((second >>> 16) & 0xFF) - ((first >>> 16) & 0xFF)) * amount);
        int green = (int) Math.round(((first >>> 8) & 0xFF) + (((second >>> 8) & 0xFF) - ((first >>> 8) & 0xFF)) * amount);
        int blue = (int) Math.round((first & 0xFF) + ((second & 0xFF) - (first & 0xFF)) * amount);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private static int clamp(int value, int length) {
        return Math.max(0, Math.min(length - 1, value));
    }

    private static void validateCutoutCoverage(NativeImage target, int sourceOpaquePixels) {
        if (sourceOpaquePixels == 0) return;
        for (int y = 0; y < target.getHeight(); y++) {
            for (int x = 0; x < target.getWidth(); x++) {
                if (alpha(target.getPixel(x, y)) == 255) return;
            }
        }
        throw new IllegalStateException("Cutout scaling made a nonblank frame blank");
    }

    public enum ResampleFilter {
        NEAREST,
        AREA,
        LINEAR,
        /** Compatibility alias for callers compiled against the earlier internal name. */
        BILINEAR;

        public static ResampleFilter fromConfig(String value) {
            if ("nearest".equalsIgnoreCase(value)) return NEAREST;
            if ("linear".equalsIgnoreCase(value)) return LINEAR;
            return AREA;
        }
    }

    public static int alpha(int color) {
        return color >>> 24;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int premultiply(int color) {
        int alpha = alpha(color);
        if (alpha == 255) {
            return color;
        }
        if (alpha == 0) {
            return 0;
        }
        int red = ((color >>> 16) & 0xFF) * alpha / 255;
        int green = ((color >>> 8) & 0xFF) * alpha / 255;
        int blue = (color & 0xFF) * alpha / 255;
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private static void restoreCutoutCoverage(
            NativeImage image,
            int sourceOpaquePixels,
            int sourcePixelCount
    ) {
        int targetPixels = image.getWidth() * image.getHeight();
        int desiredOpaque = (int) Math.round((double) sourceOpaquePixels * targetPixels / sourcePixelCount);
        if (sourceOpaquePixels > 0 && desiredOpaque == 0) {
            desiredOpaque = 1;
        }
        desiredOpaque = Math.min(targetPixels, desiredOpaque);

        int[] histogram = new int[256];
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                histogram[alpha(image.getPixel(x, y))]++;
            }
        }
        int threshold = 255;
        int aboveThreshold = 0;
        while (threshold > 0 && aboveThreshold + histogram[threshold] < desiredOpaque) {
            aboveThreshold += histogram[threshold--];
        }
        int opaqueAtThreshold = desiredOpaque - aboveThreshold;
        unpremultiply(image, true, threshold, opaqueAtThreshold);
    }

    private static void unpremultiply(
            NativeImage image,
            boolean quantizeCutout,
            int threshold,
            int opaqueAtThreshold
    ) {
        int usedAtThreshold = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getPixel(x, y);
                int alpha = alpha(color);
                int restored = unpremultiply(color, alpha);
                if (quantizeCutout) {
                    boolean opaque = alpha > threshold
                            || (alpha == threshold && usedAtThreshold++ < opaqueAtThreshold);
                    restored = withAlpha(restored, opaque ? 255 : 0);
                }
                image.setPixel(x, y, restored);
            }
        }
    }

    private static int unpremultiply(int color, int alpha) {
        if (alpha == 0) {
            return 0;
        }
        if (alpha == 255) {
            return color;
        }
        int red = Math.min(255, (((color >>> 16) & 0xFF) * 255 + alpha / 2) / alpha);
        int green = Math.min(255, (((color >>> 8) & 0xFF) * 255 + alpha / 2) / alpha);
        int blue = Math.min(255, ((color & 0xFF) * 255 + alpha / 2) / alpha);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }
}
