package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.FallbackResizeService;
import com.teenkung.packforge.paging.internal.api.ResizeRequest;
import com.teenkung.packforge.paging.internal.api.ResizeResult;

/**
 * Deterministic bilinear full-sheet scaler used when no companion provider succeeds.
 */
public class InternalSpriteScaler implements FallbackResizeService {

    @Override
    public String providerId() {
        return "resourcepackunbounded-internal";
    }

    @Override
    public int priority() {
        return Integer.MIN_VALUE;
    }

    @Override
    public boolean supports(ResizeRequest request) {
        return request.scaleDivisor() > 0
                && (request.scaleDivisor() & (request.scaleDivisor() - 1)) == 0;
    }

    @Override
    public ResizeResult resize(ResizeRequest request) {
        if (!supports(request)) {
            throw new IllegalArgumentException("Internal scaler requires a power-of-two divisor");
        }
        int[] source = request.argbPixels();
        int[] target = bilinear(source, request.sheetWidth(), request.sheetHeight(),
                request.targetSheetWidth(), request.targetSheetHeight());
        int divisor = request.scaleDivisor();
        return new ResizeResult(request.sprite(), request.targetSheetWidth(),
                request.targetSheetHeight(), request.frameWidth() / divisor,
                request.frameHeight() / divisor, target, request.animationFrames(),
                request.interpolatedFrames(), request.metadata());
    }

    private static int[] bilinear(
            int[] source,
            int sourceWidth,
            int sourceHeight,
            int targetWidth,
            int targetHeight
    ) {
        int[] target = new int[Math.multiplyExact(targetWidth, targetHeight)];
        double xRatio = (double) sourceWidth / targetWidth;
        double yRatio = (double) sourceHeight / targetHeight;
        for (int y = 0; y < targetHeight; y++) {
            double sourceY = (y + 0.5) * yRatio - 0.5;
            int y0 = Math.clamp((int) Math.floor(sourceY), 0, sourceHeight - 1);
            int y1 = Math.min(y0 + 1, sourceHeight - 1);
            double fy = Math.clamp(sourceY - Math.floor(sourceY), 0.0, 1.0);
            for (int x = 0; x < targetWidth; x++) {
                double sourceX = (x + 0.5) * xRatio - 0.5;
                int x0 = Math.clamp((int) Math.floor(sourceX), 0, sourceWidth - 1);
                int x1 = Math.min(x0 + 1, sourceWidth - 1);
                double fx = Math.clamp(sourceX - Math.floor(sourceX), 0.0, 1.0);
                int top = interpolate(source[y0 * sourceWidth + x0],
                        source[y0 * sourceWidth + x1], fx);
                int bottom = interpolate(source[y1 * sourceWidth + x0],
                        source[y1 * sourceWidth + x1], fx);
                target[y * targetWidth + x] = interpolate(top, bottom, fy);
            }
        }
        return target;
    }

    private static int interpolate(int left, int right, double amount) {
        int alpha = channel(left, right, amount, 24);
        int red = channel(left, right, amount, 16);
        int green = channel(left, right, amount, 8);
        int blue = channel(left, right, amount, 0);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int channel(int left, int right, double amount, int shift) {
        int leftValue = left >>> shift & 0xff;
        int rightValue = right >>> shift & 0xff;
        return Math.clamp((int) Math.round(leftValue + (rightValue - leftValue) * amount), 0, 255);
    }
}
