package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

/** Counts only; never serializes textures, sprites, or resource identifiers. */
public record ResourceOwnershipSnapshot(long sourceListFutures, long decodeBatchFutures,
                                        long planningFutures, long mipFutures,
                                        long pendingUploads, long ownedSpriteContents,
                                        long stagedTextureAtlases) {}
