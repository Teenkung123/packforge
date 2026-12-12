package com.teenkung.packforge.paging.internal.mc26_3.fallback;

/**
 * The alpha semantics of a sprite before it is passed to the atlas planner.
 *
 * <p>Terrain paging treats translucent sprites differently from cutout
 * sprites.  Keeping this classification explicit prevents a resize filter
 * from silently turning a cutout texture into a translucent one.</p>
 */
public enum AlphaClass {
    OPAQUE,
    CUTOUT,
    TRANSLUCENT
}
