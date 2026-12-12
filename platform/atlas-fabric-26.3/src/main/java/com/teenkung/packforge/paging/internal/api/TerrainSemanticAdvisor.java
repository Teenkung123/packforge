package com.teenkung.packforge.paging.internal.api;

import java.util.Optional;

/**
 * Optional, loader-neutral declaration source for custom terrain model semantics.
 * Registrations are captured when a reload attempt starts, so implementations must
 * return declarations without relying on mutable Minecraft renderer state.
 */
public interface TerrainSemanticAdvisor {

    /** Stable, unique integration identifier used in diagnostics. */
    String advisorId();

    /** Human-readable implementation version used in diagnostics. */
    String version();

    /**
     * Returns an exact declaration for a model identifier, or empty when this
     * advisor does not own the model. Identifiers use the normal namespace:path
     * string form and deliberately do not expose Minecraft classes through the API.
     */
    Optional<TerrainSemanticDeclaration> declarationFor(String modelId);
}
