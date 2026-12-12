package com.teenkung.packforge.paging.internal.mc26_3.packing;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.core.packing.RectangleSpec;

public final class VanillaSpriteFootprint {

    private VanillaSpriteFootprint() {
    }

    public static RectangleSpec create(
            ResourceKey id,
            int width,
            int height,
            int mipLevel,
            int anisotropyBit,
            boolean pinned,
            String coherenceGroup,
            double priorityWeight,
            double visibleQualityWeight
    ) {
        return new RectangleSpec(
                id,
                width,
                height,
                mipLevel,
                anisotropyBit,
                pinned,
                coherenceGroup,
                priorityWeight,
                visibleQualityWeight
        );
    }

    public static int padding(int mipLevel, int anisotropyBit) {
        return create(ResourceKey.parse("minecraft:test"), 1, 1, mipLevel, anisotropyBit,
                false, null, 1.0, 1.0).padding();
    }

    public static int slotDimension(int contentDimension, int mipLevel, int anisotropyBit) {
        RectangleSpec spec = create(ResourceKey.parse("minecraft:test"), contentDimension, contentDimension,
                mipLevel, anisotropyBit, false, null, 1.0, 1.0);
        return spec.slotWidth();
    }
}
