package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import java.util.Optional;

/** Count invariants for Sodium's finished canonical translucent mesh. */
public final class SodiumTranslucentMeshAudit {
    private SodiumTranslucentMeshAudit() {
    }

    public static Optional<String> mismatch(
            int inputQuads,
            int meshQuads,
            int indexQuads,
            boolean meshesWereModified
    ) {
        if (inputQuads < 0 || meshQuads < 0 || indexQuads < 0) {
            return Optional.of("canonical translucent counts must not be negative: input="
                    + inputQuads + ", mesh=" + meshQuads + ", index=" + indexQuads);
        }
        // BSP splitting changes the mesh and index counts after collection.
        // It can also leave unused mesh slots, so index count may be smaller.
        if (indexQuads > meshQuads
                || (!meshesWereModified && (inputQuads != meshQuads || indexQuads != meshQuads))) {
            return Optional.of("canonical translucent collector/mesh/index mismatch: input="
                    + inputQuads + ", mesh=" + meshQuads + ", index=" + indexQuads
                    + ", meshesWereModified=" + meshesWereModified);
        }
        return Optional.empty();
    }
}
