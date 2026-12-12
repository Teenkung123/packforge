package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.blaze3d.platform.Transparency;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;

public final class ItemMaterialRenderShim {

    private ItemMaterialRenderShim() {
    }

    public static BakedQuad.MaterialInfo create(
            Material.Baked material,
            Transparency transparency,
            int tintIndex,
            Direction shadeDirectionOverride,
            int lightEmission
    ) {
        boolean translucent = transparency.hasTranslucent();
        PhysicalRenderTypeFactory.Selection selection = AtlasFamilyRenderTypes.itemSelection(
                material.sprite(), translucent);
        AtlasSpriteIdentity.binding(material.sprite()).ifPresent(binding -> {
            RenderBindingAudit.material(binding, selection.textureId());
            if (!binding.isPageZero() && !binding.physicalTextureId().equals(selection.textureId())) {
                throw new IllegalStateException(
                        "Managed side-page material selected the wrong physical texture for "
                                + binding.spriteId() + ": expected " + binding.physicalTextureId()
                                + ", selected " + selection.textureId()
                );
            }
        });
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(material.sprite()).orElse(null);
        boolean blockFamily = binding != null
                && binding.family().equals(AtlasFamilyRegistry.BLOCKS);
        RenderType glint = glintType(selection.textureId(), translucent, blockFamily, binding);
        RenderType glintSpecial = glintSpecialType(selection.textureId(), translucent, blockFamily, binding);
        return new BakedQuad.MaterialInfo(
                material.sprite(),
                ChunkSectionLayer.byTransparency(transparency),
                selection.renderType(),
                glint,
                glintSpecial,
                tintIndex,
                shadeDirectionOverride,
                lightEmission
        );
    }

    private static RenderType glintType(
            net.minecraft.resources.Identifier texture,
            boolean translucent,
            boolean blockFamily,
            SpritePhysicalBinding binding
    ) {
        if (binding != null && binding.isPageZero()) {
            if (blockFamily) {
                return translucent ? Sheets.translucentBlockItemGlintSheet()
                        : Sheets.cutoutBlockItemGlintSheet();
            }
            return translucent ? Sheets.translucentItemGlintSheet()
                    : Sheets.cutoutItemGlintSheet();
        }
        return translucent ? RenderTypes.itemTranslucentGlint(texture)
                : RenderTypes.itemCutoutGlint(texture);
    }

    private static RenderType glintSpecialType(
            net.minecraft.resources.Identifier texture,
            boolean translucent,
            boolean blockFamily,
            SpritePhysicalBinding binding
    ) {
        if (binding != null && binding.isPageZero()) {
            if (blockFamily) {
                return translucent ? Sheets.translucentBlockItemGlintSpecialSheet()
                        : Sheets.cutoutBlockItemGlintSpecialSheet();
            }
            return translucent ? Sheets.translucentItemGlintSpecialSheet()
                    : Sheets.cutoutItemGlintSpecialSheet();
        }
        return translucent ? RenderTypes.itemTranslucentGlintSpecial(texture)
                : RenderTypes.itemCutoutGlintSpecial(texture);
    }
}
