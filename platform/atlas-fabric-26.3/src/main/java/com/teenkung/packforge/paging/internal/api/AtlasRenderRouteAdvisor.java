package com.teenkung.packforge.paging.internal.api;

import java.util.Optional;

/**
 * Optional, loader-neutral declaration source for custom atlas render routes.
 * Registrations are captured when a reload attempt starts, so implementations
 * must return declarations without relying on mutable renderer state.
 */
public interface AtlasRenderRouteAdvisor {

    /** Stable, unique integration identifier used in diagnostics. */
    String advisorId();

    /** Human-readable implementation version used in diagnostics. */
    String version();

    /**
     * Returns an exact declaration for the sprite route, or empty when this
     * advisor does not own it. The contract deliberately exposes no Minecraft
     * renderer classes.
     */
    Optional<RenderRouteDeclaration> declarationFor(AtlasFamilyKey family, ResourceKey sprite);
}
