package com.teenkung.packforge.paging.internal.mc26_3.fallback;

import com.teenkung.packforge.paging.internal.mc26_3.fallbackmixin.SpriteContentsAccessor;
import com.teenkung.packforge.paging.internal.mc26_3.fallbackmixin.SpriteContentsAnimatedTextureAccessor;
import com.teenkung.packforge.paging.internal.mc26_3.fallbackmixin.SpriteContentsFrameInfoAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.AnimationFrame;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

public final class SpriteContentsScaler {

    private static final Field ANIMATED_TEXTURE_FIELD = animatedTextureField();

    public SpriteContents scale(SpriteContents source, int divisor) {
        return scale(source, divisor, AlphaClassPreservingScaler.ResampleFilter.AREA);
    }

    /** Explicit lossy-only selection; callers map the lossy fallback config here. */
    public SpriteContents scale(SpriteContents source, int divisor, String resampleFilter) {
        return scale(source, divisor, AlphaClassPreservingScaler.ResampleFilter.fromConfig(resampleFilter));
    }

    public SpriteContents scale(
            SpriteContents source, int divisor, AlphaClassPreservingScaler.ResampleFilter filter
    ) {
        if (divisor <= 0 || (divisor & (divisor - 1)) != 0) {
            throw new IllegalArgumentException("Scale divisor must be a positive power of two");
        }
        if (divisor == 1) {
            return source;
        }
        SpriteContentsAccessor access = (SpriteContentsAccessor) source;
        NativeImage sourceImage = access.resourcepackunbounded$getOriginalImage();
        int sourceFrameWidth = source.width();
        int sourceFrameHeight = source.height();
        if (sourceImage.getWidth() % sourceFrameWidth != 0
                || sourceImage.getHeight() % sourceFrameHeight != 0) {
            throw new AtlasFallbackException(
                    "Animation sheet is not an exact frame grid for " + source.name()
            );
        }
        int columns = sourceImage.getWidth() / sourceFrameWidth;
        int rows = sourceImage.getHeight() / sourceFrameHeight;
        int targetFrameWidth = Math.max(1, sourceFrameWidth / divisor);
        int targetFrameHeight = Math.max(1, sourceFrameHeight / divisor);
        int targetWidth = columns * targetFrameWidth;
        int targetHeight = rows * targetFrameHeight;
        NativeImage targetImage = new NativeImage(sourceImage.format(), targetWidth, targetHeight, false);
        boolean transferred = false;
        try {
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < columns; column++) {
                    try (NativeImage scaledFrame = new NativeImage(
                            sourceImage.format(), targetFrameWidth, targetFrameHeight, false
                    )) {
                        AlphaClass alphaClass = AlphaClassPreservingScaler.classify(
                                sourceImage, column * sourceFrameWidth, row * sourceFrameHeight,
                                sourceFrameWidth, sourceFrameHeight);
                        AlphaClassPreservingScaler.scaleFrame(
                                sourceImage,
                                column * sourceFrameWidth,
                                row * sourceFrameHeight,
                                sourceFrameWidth,
                                sourceFrameHeight,
                                scaledFrame,
                                alphaClass,
                                filter
                        );
                        AlphaClass resultFrameClass = AlphaClassPreservingScaler.classify(scaledFrame);
                        if (alphaClass != resultFrameClass) {
                            throw new AtlasFallbackException("Scaling changed alpha semantics for frame "
                                    + column + ',' + row + " of " + source.name() + ": "
                                    + alphaClass + " -> " + resultFrameClass);
                        }
                        copyFrame(
                                scaledFrame,
                                targetImage,
                                column * targetFrameWidth,
                                row * targetFrameHeight
                        );
                    }
                }
            }
            FrameSize targetFrame = new FrameSize(
                    targetFrameWidth,
                    targetFrameHeight
            );
            Optional<AnimationMetadataSection> animation = reconstructAnimation(access, targetFrame);
            TextureMetadataSection texture = new TextureMetadataSection(
                    false,
                    false,
                    access.resourcepackunbounded$getMipmapStrategy(),
                    access.resourcepackunbounded$getAlphaCutoffBias()
            );
            SpriteContents result = new SpriteContents(
                    source.name(),
                    targetFrame,
                    targetImage,
                    animation,
                    access.resourcepackunbounded$getAdditionalMetadata(),
                    Optional.of(texture)
            );
            AlphaClass sourceAlphaClass = AlphaClassPreservingScaler.classify(sourceImage);
            AlphaClass resultAlphaClass = AlphaClassPreservingScaler.classify(targetImage);
            ScaleAlphaAudit.record(source.name(), divisor, sourceAlphaClass, resultAlphaClass);
            if (sourceAlphaClass != resultAlphaClass) {
                transferred = true;
                result.close();
                throw new AtlasFallbackException(
                        "Scaling changed alpha semantics for " + source.name()
                                + ": " + sourceAlphaClass + " -> " + resultAlphaClass
                );
            }
            transferred = true;
            source.close();
            return result;
        } finally {
            if (!transferred) {
                targetImage.close();
            }
        }
    }

    public AlphaClass alphaClass(SpriteContents source) {
        SpriteContentsAccessor access = (SpriteContentsAccessor) source;
        return AlphaClassPreservingScaler.classify(access.resourcepackunbounded$getOriginalImage());
    }

    private static Optional<AnimationMetadataSection> reconstructAnimation(
            SpriteContentsAccessor source,
            FrameSize targetFrame
    ) {
        Object animatedTexture = animatedTexture(source);
        if (animatedTexture == null) {
            return Optional.empty();
        }
        SpriteContentsAnimatedTextureAccessor animation =
                (SpriteContentsAnimatedTextureAccessor) animatedTexture;
        List<AnimationFrame> frames = animation.resourcepackunbounded$getFrames().stream()
                .map(SpriteContentsFrameInfoAccessor.class::cast)
                .map(frame -> new AnimationFrame(
                        frame.resourcepackunbounded$getIndex(),
                        Optional.of(frame.resourcepackunbounded$getTime())
                ))
                .toList();
        int resolvedDefaultFrameTime =
                ((SpriteAnimationMetadata) source).resourcepackunbounded$defaultFrameTime();
        return Optional.of(new AnimationMetadataSection(
                Optional.of(frames),
                Optional.of(targetFrame.width()),
                Optional.of(targetFrame.height()),
                resolvedDefaultFrameTime,
                animation.resourcepackunbounded$getInterpolateFrames()
        ));
    }

    private static void copyFrame(
            NativeImage source,
            NativeImage target,
            int targetX,
            int targetY
    ) {
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                target.setPixel(targetX + x, targetY + y, source.getPixel(x, y));
            }
        }
    }

    private static Object animatedTexture(SpriteContentsAccessor source) {
        try {
            return ANIMATED_TEXTURE_FIELD.get(source);
        } catch (IllegalAccessException failure) {
            throw new AtlasFallbackException(
                    "Could not read the Minecraft 26.1 SpriteContents animation state",
                    failure
            );
        }
    }

    private static Field animatedTextureField() {
        try {
            Field field = SpriteContents.class.getDeclaredField("animatedTexture");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }
}
