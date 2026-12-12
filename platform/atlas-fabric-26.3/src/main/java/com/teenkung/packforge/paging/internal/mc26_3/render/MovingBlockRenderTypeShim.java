package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;

/** Selects the physical blocks-atlas texture for moving and falling block quads. */
public final class MovingBlockRenderTypeShim {

    private MovingBlockRenderTypeShim() {
    }

    public static RenderType select(BakedQuad quad, ChunkSectionLayer layer, RenderType vanillaType) {
        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(quad.materialInfo().sprite()).orElse(null);
        if (binding == null) {
            return vanillaType;
        }
        if (binding.isPageZero()) {
            return vanillaType;
        }
        if (layer == ChunkSectionLayer.TRANSLUCENT) {
            RenderBindingAudit.route(
                    RenderRoute.MOVING_BLOCK,
                    RenderBindingAudit.Outcome.UNSUPPORTED,
                    binding,
                    vanillaType.toString(),
                    PhysicalRenderTypeRetexturer.describeTextureBindings(vanillaType),
                    vanillaType.toString(),
                    PhysicalRenderTypeRetexturer.describeTextureBindings(vanillaType),
                    null
            );
            RenderBindingAudit.managedSidePageOriginalFallback(
                    binding,
                    "moving_block_translucent",
                    vanillaType
            );
            return vanillaType;
        }

        RuntimeHookAudit.record("movingBlockPhysicalPageSubmit");
        PhysicalRenderTypeRetexturer.Selection selection =
                PhysicalRenderTypeRetexturer.selectDeclaredFamilyTexture(
                        RenderRoute.MOVING_BLOCK,
                        vanillaType,
                        binding,
                        AtlasFamilyRegistry.BLOCKS.canonicalTextureId()
                );
        if (!selection.canRetexture()) {
            RenderBindingAudit.managedSidePageOriginalFallback(
                    binding,
                    "moving_block",
                    vanillaType
            );
            return vanillaType;
        }
        RenderType selected = selection.renderType();
        RenderBindingAudit.movingBlockPhysicalGroup(binding);
        RenderBindingAudit.nonChunkBlock(binding, selection.selectedTexture());
        return selected;
    }

    public static void clear() {
        /*
         * Moving block types are owned by the generic generation-qualified
         * retexturer cache. Its lifecycle is cleared with all physical types.
         */
    }
}
