package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class AtlasFamilyRegistry {

    public static final AtlasFamily BLOCKS = new AtlasFamily(
            AtlasFamilyKey.BLOCKS,
            AtlasIds.BLOCKS,
            Identifier.withDefaultNamespace("textures/atlas/blocks.png"),
            true,
            true
    );
    public static final AtlasFamily ITEMS = new AtlasFamily(
            AtlasFamilyKey.ITEMS,
            AtlasIds.ITEMS,
            Identifier.withDefaultNamespace("textures/atlas/items.png"),
            false,
            false
    );
    public static final AtlasFamily PARTICLES = new AtlasFamily(
            AtlasFamilyKey.PARTICLES,
            AtlasIds.PARTICLES,
            Identifier.withDefaultNamespace("textures/atlas/particles.png"),
            false,
            false
    );
    public static final List<AtlasFamily> ALL = List.of(BLOCKS, ITEMS, PARTICLES);

    private static final Map<Identifier, AtlasFamily> BY_DEFINITION = index(AtlasFamily::definitionId);
    private static final Map<Identifier, AtlasFamily> BY_TEXTURE = index(AtlasFamily::canonicalTextureId);

    private AtlasFamilyRegistry() {
    }

    public static Optional<AtlasFamily> byDefinition(Identifier definitionId) {
        return Optional.ofNullable(BY_DEFINITION.get(definitionId));
    }

    public static Optional<AtlasFamily> byCanonicalTexture(Identifier textureId) {
        return Optional.ofNullable(BY_TEXTURE.get(textureId));
    }

    public static Optional<AtlasFamily> byKey(AtlasFamilyKey key) {
        return ALL.stream().filter(family -> family.id().equals(key)).findFirst();
    }

    private static Map<Identifier, AtlasFamily> index(Function<AtlasFamily, Identifier> key) {
        return ALL.stream().collect(Collectors.toUnmodifiableMap(key, Function.identity()));
    }
}
