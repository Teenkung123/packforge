package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AtlasFamilyRenderTypes {

    private static final Map<ItemKey, RenderType> ITEM_TYPES = new ConcurrentHashMap<>();
    private static final Map<ParticleKey, SingleQuadParticle.Layer> PARTICLE_LAYERS = new ConcurrentHashMap<>();

    private AtlasFamilyRenderTypes() {
    }

    public static RenderType item(TextureAtlasSprite sprite, boolean translucent) {
        return itemSelection(sprite, translucent).renderType();
    }

    static PhysicalRenderTypeFactory.Selection itemSelection(TextureAtlasSprite sprite, boolean translucent) {
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(sprite).orElse(null);
        if (binding != null && (binding.family().equals(AtlasFamilyRegistry.BLOCKS)
                || binding.family().equals(AtlasFamilyRegistry.ITEMS))) {
            return PhysicalRenderTypeFactory.item(binding, translucent);
        }
        Identifier texture = sprite.atlasLocation();
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        if (texture.equals(AtlasFamilyRegistry.BLOCKS.canonicalTextureId())) {
            return new PhysicalRenderTypeFactory.Selection(
                    translucent ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet(), texture);
        }
        if (texture.equals(AtlasFamilyRegistry.ITEMS.canonicalTextureId())) {
            return new PhysicalRenderTypeFactory.Selection(
                    translucent ? Sheets.translucentItemSheet() : Sheets.cutoutItemSheet(), texture);
        }
        if (registry.isTextureInFamily(texture, AtlasFamilyRegistry.BLOCKS)
                || registry.isTextureInFamily(texture, AtlasFamilyRegistry.ITEMS)) {
            return new PhysicalRenderTypeFactory.Selection(ITEM_TYPES.computeIfAbsent(
                    new ItemKey(texture, translucent),
                    key -> translucent ? RenderTypes.itemTranslucent(texture) : RenderTypes.itemCutout(texture)
            ), texture);
        }
        if (isManagedRuntimeTexture(texture)) {
            return new PhysicalRenderTypeFactory.Selection(ITEM_TYPES.computeIfAbsent(
                    new ItemKey(texture, translucent),
                    key -> translucent ? RenderTypes.itemTranslucent(texture) : RenderTypes.itemCutout(texture)
            ), texture);
        }
        return new PhysicalRenderTypeFactory.Selection(
                translucent ? Sheets.translucentItemSheet() : Sheets.cutoutItemSheet(), texture);
    }

    public static SingleQuadParticle.@Nullable Layer extraPageParticleLayer(TextureAtlasSprite sprite) {
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(sprite).orElse(null);
        if (binding != null && binding.family().equals(AtlasFamilyRegistry.PARTICLES)) {
            if (binding.isPageZero()) return null;
            boolean translucent = sprite.transparency().hasTranslucent();
            RenderBindingAudit.particleLayer(binding, binding.physicalTextureId());
            return PARTICLE_LAYERS.computeIfAbsent(new ParticleKey(binding.physicalTextureId(), translucent),
                    key -> new SingleQuadParticle.Layer(translucent, key.texture(),
                            translucent ? RenderPipelines.TRANSLUCENT_PARTICLE : RenderPipelines.OPAQUE_PARTICLE,
                            translucent ? RenderPipelines.OIT_PARTICLE : null));
        }
        Identifier texture = sprite.atlasLocation();
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        if (texture.equals(AtlasFamilyRegistry.BLOCKS.canonicalTextureId())
                || texture.equals(AtlasFamilyRegistry.ITEMS.canonicalTextureId())
                || texture.equals(AtlasFamilyRegistry.PARTICLES.canonicalTextureId())) {
            return null;
        }
        if (registry.familyForTexture(texture).isEmpty() && !isManagedRuntimeTexture(texture)) {
            return null;
        }
        boolean translucent = sprite.transparency().hasTranslucent();
        return PARTICLE_LAYERS.computeIfAbsent(
                new ParticleKey(texture, translucent),
                key -> new SingleQuadParticle.Layer(
                        translucent,
                        texture,
                        translucent ? RenderPipelines.TRANSLUCENT_PARTICLE : RenderPipelines.OPAQUE_PARTICLE,
                        translucent ? RenderPipelines.OIT_PARTICLE : null
                )
        );
    }

    public static void clearPhysicalPageCaches() {
        ITEM_TYPES.clear();
        PARTICLE_LAYERS.clear();
        PhysicalRenderTypeFactory.clear();
        MovingBlockRenderTypeShim.clear();
        PhysicalRenderTypeRetexturer.clear();
    }

    private static boolean isManagedRuntimeTexture(Identifier texture) {
        return texture.getNamespace().equals("resourcepackunbounded")
                && texture.getPath().startsWith("textures/atlas/runtime/");
    }

    private record ItemKey(Identifier texture, boolean translucent) {
    }

    private record ParticleKey(Identifier texture, boolean translucent) {
    }
}
