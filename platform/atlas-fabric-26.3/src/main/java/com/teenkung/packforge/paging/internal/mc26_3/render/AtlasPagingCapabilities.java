package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;

/**
 * Immutable implementation capability declaration. A maximum of {@code 0}
 * means that the adapter has no smaller implementation-specific ceiling; the
 * planner still applies its independent deterministic denial-of-service bound.
 */
public record AtlasPagingCapabilities(
        boolean blockTerrainPaging,
        int maximumBlockPages,
        int maximumItemPages,
        int maximumParticlePages,
        boolean generationSafe,
        boolean pbrCompanionsSupported,
        TranslucentTerrainStrategy translucentTerrainStrategy
) {

    public AtlasPagingCapabilities {
        java.util.Objects.requireNonNull(translucentTerrainStrategy, "translucentTerrainStrategy");
        if (maximumBlockPages < 0 || maximumItemPages < 0 || maximumParticlePages < 0) {
            throw new IllegalArgumentException("Atlas page capability ceilings cannot be negative");
        }
        if (!blockTerrainPaging && maximumBlockPages == 0) {
            maximumBlockPages = 1;
        }
    }

    public int maximumPages(AtlasFamilyKey family) {
        if (family.equals(AtlasFamilyKey.BLOCKS)) {
            return maximumBlockPages;
        }
        if (family.equals(AtlasFamilyKey.ITEMS)) {
            return maximumItemPages;
        }
        if (family.equals(AtlasFamilyKey.PARTICLES)) {
            return maximumParticlePages;
        }
        throw new IllegalArgumentException("Unknown atlas family: " + family);
    }

    public static AtlasPagingCapabilities dynamic(boolean blockTerrainPaging, boolean pbrCompanionsSupported) {
        return new AtlasPagingCapabilities(
                blockTerrainPaging,
                blockTerrainPaging ? 0 : 1,
                0,
                0,
                true,
                pbrCompanionsSupported,
                TranslucentTerrainStrategy.SINGLE_CANONICAL_PAGE
        );
    }
}
