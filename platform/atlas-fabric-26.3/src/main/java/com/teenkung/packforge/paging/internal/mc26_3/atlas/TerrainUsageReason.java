package com.teenkung.packforge.paging.internal.mc26_3.atlas;

/** Why a terrain sprite must remain on the canonical translucent atlas page. */
public enum TerrainUsageReason {
    FLUID,
    FORCE_TRANSLUCENT,
    CUBOID_FACE_REGION,
    INTERMEDIATE_ALPHA_FACE_REGION,
    UNKNOWN_CUSTOM_GEOMETRY,
    MALFORMED_UV,
    CONSERVATIVE_WHOLE_SPRITE,
    API_DECLARATION,
    USER_OR_API_PIN
}
