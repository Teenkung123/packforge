package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import com.teenkung.packforge.paging.internal.api.CoherenceDeclaration;
import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Loader-neutral mandatory constraints for the blocks atlas.
 */
public final class BuiltinAtlasConstraints {

    public static final ResourceKey MISSING = ResourceKey.parse("minecraft:missingno");
    public static final ResourceKey WATER_STILL =
            ResourceKey.parse("minecraft:block/water_still");
    public static final ResourceKey WATER_FLOW =
            ResourceKey.parse("minecraft:block/water_flow");
    public static final ResourceKey WATER_OVERLAY =
            ResourceKey.parse("minecraft:block/water_overlay");
    public static final ResourceKey LAVA_STILL =
            ResourceKey.parse("minecraft:block/lava_still");
    public static final ResourceKey LAVA_FLOW =
            ResourceKey.parse("minecraft:block/lava_flow");

    public static final Set<ResourceKey> WATER =
            Set.of(WATER_STILL, WATER_FLOW, WATER_OVERLAY);
    public static final Set<ResourceKey> LAVA = Set.of(LAVA_STILL, LAVA_FLOW);
    public static final Set<ResourceKey> MANDATORY_FLUID_PINS =
            Set.of(WATER_STILL, WATER_FLOW, WATER_OVERLAY, LAVA_STILL, LAVA_FLOW);

    private BuiltinAtlasConstraints() {
    }

    public static List<CoherenceDeclaration> coherentGroups() {
        return List.of(
                new CoherenceDeclaration(AtlasFamilyKey.BLOCKS, "water", WATER,
                        "resourcepackunbounded"),
                new CoherenceDeclaration(AtlasFamilyKey.BLOCKS, "lava", LAVA,
                        "resourcepackunbounded")
        );
    }

    public static Set<ResourceKey> mandatoryPageZeroPins(
            Set<ResourceKey> translucentSprites,
            Set<ResourceKey> forceTranslucentSprites,
            Set<ResourceKey> configuredSprites,
            Set<ResourceKey> providerSprites,
            Set<ResourceKey> latePins
    ) {
        LinkedHashSet<ResourceKey> result = new LinkedHashSet<>();
        result.add(MISSING);
        result.addAll(MANDATORY_FLUID_PINS);
        result.addAll(Objects.requireNonNull(translucentSprites, "translucentSprites"));
        result.addAll(Objects.requireNonNull(forceTranslucentSprites, "forceTranslucentSprites"));
        result.addAll(Objects.requireNonNull(configuredSprites, "configuredSprites"));
        result.addAll(Objects.requireNonNull(providerSprites, "providerSprites"));
        result.addAll(Objects.requireNonNull(latePins, "latePins"));
        return Set.copyOf(result);
    }
}
