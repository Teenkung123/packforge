package com.teenkung.packforge.paging.internal.core.packing;

import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.Objects;

/**
 * One sprite footprint. Width and height describe the unpadded logical contents.
 */
public record RectangleSpec(
        ResourceKey id,
        int width,
        int height,
        int mipLevel,
        int anisotropyBit,
        boolean pinnedToPageZero,
        String coherenceGroup,
        double priorityWeight,
        double visibleQualityWeight
) {
    public RectangleSpec {
        Objects.requireNonNull(id, "id");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Sprite dimensions must be positive");
        }
        if (mipLevel < 0 || mipLevel > 30) {
            throw new IllegalArgumentException("mipLevel must be between 0 and 30");
        }
        if (anisotropyBit < 0) {
            throw new IllegalArgumentException("anisotropyBit must not be negative");
        }
        coherenceGroup = coherenceGroup == null || coherenceGroup.isBlank() ? null : coherenceGroup;
        if (!Double.isFinite(priorityWeight) || priorityWeight <= 0.0) {
            throw new IllegalArgumentException("priorityWeight must be finite and positive");
        }
        if (!Double.isFinite(visibleQualityWeight) || visibleQualityWeight <= 0.0) {
            throw new IllegalArgumentException("visibleQualityWeight must be finite and positive");
        }
    }

    public RectangleSpec(ResourceKey id, int width, int height, int mipLevel, int anisotropyBit) {
        this(id, width, height, mipLevel, anisotropyBit, false, null, 1.0, 1.0);
    }

    public int alignment() {
        return 1 << mipLevel;
    }

    public int padding() {
        int exponent = Math.clamp(anisotropyBit - 1, 0, 4);
        return Math.multiplyExact(alignment(), 1 << exponent);
    }

    public int slotWidth() {
        return ceilToMultiple(Math.addExact(width, Math.multiplyExact(2, padding())), alignment());
    }

    public int slotHeight() {
        return ceilToMultiple(Math.addExact(height, Math.multiplyExact(2, padding())), alignment());
    }

    public long slotArea() {
        return (long) slotWidth() * slotHeight();
    }

    public RectangleSpec withQuality(int newMipLevel, int newAnisotropyBit) {
        return new RectangleSpec(id, width, height, newMipLevel, newAnisotropyBit,
                pinnedToPageZero, coherenceGroup, priorityWeight, visibleQualityWeight);
    }

    public RectangleSpec scaledBy(int divisor) {
        if (divisor <= 0 || (divisor & (divisor - 1)) != 0) {
            throw new IllegalArgumentException("Scale divisor must be a positive power of two");
        }
        if (width % divisor != 0 || height % divisor != 0) {
            throw new IllegalArgumentException("Scale divisor must preserve the exact aspect ratio");
        }
        return new RectangleSpec(id, width / divisor, height / divisor,
                mipLevel, anisotropyBit, pinnedToPageZero, coherenceGroup,
                priorityWeight, visibleQualityWeight);
    }

    public static int ceilToMultiple(int value, int multiple) {
        if (value < 0 || multiple <= 0) {
            throw new IllegalArgumentException("value must be non-negative and multiple positive");
        }
        return Math.multiplyExact(Math.floorDiv(Math.addExact(value, multiple - 1), multiple), multiple);
    }
}
