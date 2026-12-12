package com.teenkung.packforge.paging.internal.mc26_3.atlas;

/** Normalized sprite UV region used by terrain semantic transparency analysis. */
public record TerrainUvRegion(float minU, float minV, float maxU, float maxV) {

    public TerrainUvRegion {
        if (!Float.isFinite(minU) || !Float.isFinite(minV)
                || !Float.isFinite(maxU) || !Float.isFinite(maxV)
                || minU < 0.0F || minV < 0.0F
                || maxU > 1.0F || maxV > 1.0F
                || minU >= maxU || minV >= maxV) {
            throw new IllegalArgumentException("Terrain UV region must be finite, normalized and non-empty");
        }
    }
}
