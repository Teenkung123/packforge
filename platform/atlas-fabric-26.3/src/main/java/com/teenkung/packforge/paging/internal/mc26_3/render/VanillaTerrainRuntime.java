package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;

public final class VanillaTerrainRuntime {

    private VanillaTerrainRuntime() {
    }

    public static boolean active() {
        return AtlasPageRegistry.instance().snapshot(AtlasFamilyRegistry.BLOCKS)
                .map(snapshot -> snapshot.pages().size() > 1)
                .orElse(false);
    }

    public static long generation() {
        return AtlasPageRegistry.instance().snapshot(AtlasFamilyRegistry.BLOCKS)
                .map(snapshot -> snapshot.generation())
                .orElse(-1L);
    }
}
