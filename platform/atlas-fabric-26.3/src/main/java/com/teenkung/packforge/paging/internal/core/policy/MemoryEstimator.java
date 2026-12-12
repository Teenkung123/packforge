package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.core.packing.PageLayout;

import java.util.Collection;
import java.util.Objects;

/**
 * Conservative RGBA8 allocation estimate including the selected mip chain.
 */
public final class MemoryEstimator {

    private static final int BYTES_PER_TEXEL = 4;

    /** Conservative headroom for old and new RGBA page storage during upload. */
    public static long replacementAllowance(long generationBudget, long activeBytes, long retainedBytes) {
        if (generationBudget <= 0 || activeBytes < 0 || retainedBytes < 0)
            throw new IllegalArgumentException("Invalid atlas memory estimate");
        long total = 256L << 20;
        if (activeBytes >= total || retainedBytes >= total - activeBytes)
            return 0L;
        return Math.min(generationBudget, total - activeBytes - retainedBytes);
    }

    public long estimateBytes(Collection<PageLayout> pages, int mipLevel) {
        Objects.requireNonNull(pages, "pages");
        if (mipLevel < 0 || mipLevel > 30) {
            throw new IllegalArgumentException("mipLevel must be between 0 and 30");
        }
        long total = 0;
        for (PageLayout page : pages) {
            total = Math.addExact(total, estimatePageBytes(page.width(), page.height(), mipLevel));
        }
        return total;
    }

    public long estimatePageBytes(int width, int height, int mipLevel) {
        if (width <= 0 || height <= 0 || mipLevel < 0 || mipLevel > 30) {
            throw new IllegalArgumentException("Invalid page or mip dimensions");
        }
        long texels = 0;
        int levelWidth = width;
        int levelHeight = height;
        for (int level = 0; level <= mipLevel; level++) {
            texels = Math.addExact(texels, Math.multiplyExact((long) levelWidth, levelHeight));
            levelWidth = Math.max(1, levelWidth / 2);
            levelHeight = Math.max(1, levelHeight / 2);
        }
        return Math.multiplyExact(texels, BYTES_PER_TEXEL);
    }
}
