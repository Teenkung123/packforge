package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.core.policy.QualityProfile;

public record AtlasQualityProfile(int mipLevel, int anisotropyBit, boolean selectivelyScaled) {
    public AtlasQualityProfile {
        if (mipLevel < 0 || anisotropyBit < 0) {
            throw new IllegalArgumentException("Atlas quality values must not be negative");
        }
    }

    public static AtlasQualityProfile fromCore(QualityProfile profile, boolean selectivelyScaled) {
        return new AtlasQualityProfile(profile.mipLevel(), profile.anisotropyBit(), selectivelyScaled);
    }

    public int alignment() {
        return 1 << mipLevel;
    }

    public int padding() {
        return alignment() << Math.clamp(anisotropyBit - 1, 0, 4);
    }
}
