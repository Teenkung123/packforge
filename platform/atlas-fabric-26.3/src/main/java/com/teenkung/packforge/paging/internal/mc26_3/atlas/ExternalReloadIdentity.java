package com.teenkung.packforge.paging.internal.mc26_3.atlas;

/** Immutable identity allocated once for each externally initiated resource reload. */
public record ExternalReloadIdentity(long id, String packFingerprint) {
}
