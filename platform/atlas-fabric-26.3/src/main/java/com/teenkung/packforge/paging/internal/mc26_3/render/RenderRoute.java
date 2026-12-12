package com.teenkung.packforge.paging.internal.mc26_3.render;

/** Stable route categories used by physical atlas binding selection and diagnostics. */
public enum RenderRoute {
    /** Diagnostic-only category; never owns physical texture substitution. */
    MODEL,
    /** Diagnostic-only category; never owns physical texture substitution. */
    MODEL_PART,
    BLOCK_MODEL,
    MOVING_BLOCK,
    SPRITE_ID_STANDARD,
    EXTERNAL_DECLARED_ADAPTER,
    /** Legacy diagnostic categories retained for report compatibility. */
    CRUMBLING,
    ENTITY_OVERLAY,
    SPECIAL_MODEL,
    EXTERNAL_STANDARD_API;

    public boolean ownsPhysicalTextureSubstitution() {
        return this == BLOCK_MODEL
                || this == MOVING_BLOCK
                || this == SPRITE_ID_STANDARD
                || this == EXTERNAL_DECLARED_ADAPTER;
    }
}
