package com.teenkung.packforge.paging.internal.mc26_3.render;

public record TerrainBackendDiagnostics(
        String backendId,
        long generation,
        int pageCount,
        long routedQuads,
        long staleOutputsRejected,
        long rebuildRequests,
        String lastFailure
) {
}
