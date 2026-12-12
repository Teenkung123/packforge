package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import net.minecraft.resources.Identifier;

import java.util.Objects;

public record AtlasFamily(
        AtlasFamilyKey id,
        Identifier definitionId,
        Identifier canonicalTextureId,
        boolean mipmapped,
        boolean terrainFamily
) {
    public AtlasFamily {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(definitionId, "definitionId");
        Objects.requireNonNull(canonicalTextureId, "canonicalTextureId");
    }

    public Identifier pageTextureId(int pageIndex) {
        return pageTextureId(0L, pageIndex);
    }

    public Identifier pageTextureId(long generation, int pageIndex) {
        if (pageIndex < 0) {
            throw new IllegalArgumentException("pageIndex must not be negative");
        }
        if (pageIndex == 0) {
            return canonicalTextureId;
        }
        return Identifier.fromNamespaceAndPath(
                "resourcepackunbounded",
                "textures/atlas/runtime/" + pageStem() + "/g_" + generation + "/page_" + pageIndex + ".png"
        );
    }

    private String pageStem() {
        String path = canonicalTextureId.getPath();
        int slash = path.lastIndexOf('/');
        int extension = path.lastIndexOf('.');
        return path.substring(slash + 1, extension < 0 ? path.length() : extension);
    }
}
