package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Reload-scoped knowledge of every sprite referenced by a baked fluid model.
 *
 * <p>The bootstrap set covers the first vanilla model bake. Every
 * {@code FluidStateModelSet} construction replaces it with the complete baked
 * model dependency set, including models added by loaders or other mods.
 */
public final class FluidSpriteDiscoveryCache {

    private static final Set<Identifier> BOOTSTRAP_SPRITES = Set.of(
            Identifier.withDefaultNamespace("block/water_still"),
            Identifier.withDefaultNamespace("block/water_flow"),
            Identifier.withDefaultNamespace("block/water_overlay"),
            Identifier.withDefaultNamespace("block/lava_still"),
            Identifier.withDefaultNamespace("block/lava_flow")
    );
    private static final FluidSpriteDiscoveryCache INSTANCE = new FluidSpriteDiscoveryCache();

    private final AtomicReference<Snapshot> current =
            new AtomicReference<>(new Snapshot(BOOTSTRAP_SPRITES));

    private FluidSpriteDiscoveryCache() {
    }

    public static FluidSpriteDiscoveryCache instance() {
        return INSTANCE;
    }

    public Snapshot snapshot() {
        return current.get();
    }

    public void capture(Collection<FluidModel> models, FluidModel missingModel) {
        Objects.requireNonNull(models, "models");
        LinkedHashSet<Identifier> spriteIds = new LinkedHashSet<>(BOOTSTRAP_SPRITES);
        models.forEach(model -> addModelSprites(spriteIds, model));
        addModelSprites(spriteIds, Objects.requireNonNull(missingModel, "missingModel"));
        current.set(new Snapshot(spriteIds));
    }

    /**
     * Retains a model first encountered at runtime so the next reload can pin
     * it without scanning fluids in the terrain compilation hot path.
     */
    public void observe(FluidModel model) {
        Objects.requireNonNull(model, "model");
        current.updateAndGet(previous -> {
            LinkedHashSet<Identifier> spriteIds = new LinkedHashSet<>(previous.spriteIds());
            addModelSprites(spriteIds, model);
            return spriteIds.equals(previous.spriteIds()) ? previous : new Snapshot(spriteIds);
        });
    }

    private static void addModelSprites(Set<Identifier> target, FluidModel model) {
        addMaterialSprite(target, model.stillMaterial());
        addMaterialSprite(target, model.flowingMaterial());
        if (model.overlayMaterial() != null) {
            addMaterialSprite(target, model.overlayMaterial());
        }
    }

    private static void addMaterialSprite(Set<Identifier> target, Material.Baked material) {
        target.add(material.sprite().contents().name());
    }

    public record Snapshot(Set<Identifier> spriteIds) {

        public Snapshot {
            spriteIds = Set.copyOf(spriteIds);
        }

        public boolean contains(Identifier spriteId) {
            return spriteIds.contains(spriteId);
        }
    }
}
