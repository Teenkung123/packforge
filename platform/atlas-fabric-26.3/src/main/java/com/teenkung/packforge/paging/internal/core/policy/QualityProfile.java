package com.teenkung.packforge.paging.internal.core.policy;

import java.util.ArrayList;
import java.util.List;

public record QualityProfile(int mipLevel, int anisotropyBit) {
    public QualityProfile {
        if (mipLevel < 0 || mipLevel > 30 || anisotropyBit < 0) {
            throw new IllegalArgumentException("Quality values must not be negative");
        }
    }

    /**
     * Exact bounded ordering: reduce padding at requested mip first, then mip.
     */
    public static List<QualityProfile> ladder(
            int requestedMipLevel,
            int requestedAnisotropyBit,
            int minimumMipLevel
    ) {
        if (minimumMipLevel < 0 || minimumMipLevel > requestedMipLevel
                || requestedAnisotropyBit < 0) {
            throw new IllegalArgumentException("Invalid quality ladder bounds");
        }
        List<QualityProfile> result = new ArrayList<>();
        for (int anisotropy = requestedAnisotropyBit; anisotropy >= 0; anisotropy--) {
            QualityProfile profile = new QualityProfile(requestedMipLevel, anisotropy);
            if (!result.contains(profile)) {
                result.add(profile);
            }
        }
        for (int mip = requestedMipLevel - 1; mip >= minimumMipLevel; mip--) {
            result.add(new QualityProfile(mip, 0));
        }
        return List.copyOf(result);
    }

    /**
     * Mirrors vanilla's capability reduction using minimum dimensions and their
     * lowest set bit. A family shares the returned mip level.
     */
    public static int selectSupportedMipLevel(
            int requestedMipLevel,
            int minimumMipLevel,
            int minimumSpriteWidth,
            int minimumSpriteHeight
    ) {
        if (requestedMipLevel < 0 || minimumMipLevel < 0
                || minimumMipLevel > requestedMipLevel
                || minimumSpriteWidth <= 0 || minimumSpriteHeight <= 0) {
            throw new IllegalArgumentException("Invalid mip selection input");
        }
        int smallestDimension = Math.min(minimumSpriteWidth, minimumSpriteHeight);
        int lowestAlignment = Integer.lowestOneBit(smallestDimension);
        int capability = 31 - Integer.numberOfLeadingZeros(lowestAlignment);
        return Math.max(minimumMipLevel, Math.min(requestedMipLevel, capability));
    }
}
