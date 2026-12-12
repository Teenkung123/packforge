package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.resources.Identifier;

public record FamilyInterceptionRecord(
        AtlasFamily family,
        int hookInvocations,
        FamilyInterceptionStatus status,
        String reason,
        Identifier observedDefinition,
        Identifier observedTexture,
        int decodedSpriteCount,
        int plannedPageCount
) {
    static FamilyInterceptionRecord expected(AtlasFamily family) {
        return new FamilyInterceptionRecord(family, 0, FamilyInterceptionStatus.EXPECTED, "", null, null, 0, 0);
    }
}
