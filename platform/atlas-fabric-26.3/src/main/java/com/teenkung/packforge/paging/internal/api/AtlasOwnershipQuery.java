package com.teenkung.packforge.paging.internal.api;

/**
 * Immutable ownership status for one atlas family in one reload generation.
 *
 * @param configuredOwner whether ResourcePack Unbounded owns planning for the family
 * @param activePaged whether the committed snapshot uses more than one physical page
 * @param fallbackApplied whether bounded quality fallback changed the requested quality
 * @param generation reload generation, or zero before the first reload
 */
public record AtlasOwnershipQuery(
        boolean configuredOwner,
        boolean activePaged,
        boolean fallbackApplied,
        long generation
) {
}
