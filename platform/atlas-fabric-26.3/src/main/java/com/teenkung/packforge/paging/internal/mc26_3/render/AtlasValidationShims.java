package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import java.util.List;

public final class AtlasValidationShims {

    private AtlasValidationShims() {
    }

    public static void validateItemModel(List<BakedQuad> quads) {
        if (quads.isEmpty()) {
            return;
        }
        var expected = AtlasSpriteIdentity.family(quads.getFirst().materialInfo().sprite())
                .orElseThrow(() -> new IllegalArgumentException("Unknown atlas in item model"));
        if (!expected.equals(AtlasFamilyRegistry.BLOCKS) && !expected.equals(AtlasFamilyRegistry.ITEMS)) {
            throw new IllegalArgumentException("Atlas family " + expected.id() + " can't be used for item models");
        }
        for (BakedQuad quad : quads) {
            var actual = AtlasSpriteIdentity.family(quad.materialInfo().sprite())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown atlas in item model"));
            if (!actual.equals(expected)) {
                throw new IllegalArgumentException("Multiple logical atlas families used in item model: "
                        + expected.id() + " and " + actual.id());
            }
        }
    }
}
