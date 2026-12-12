package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.teenkung.packforge.paging.internal.mc26_3.render.NonChunkBlockModelRenderShim;
import com.teenkung.packforge.paging.internal.mc26_3.render.RenderBindingAudit;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SubmitNodeCollection.class)
abstract class SubmitNodeCollectionMixin {

    @WrapMethod(
            method = "submitBlockModel("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/rendertype/RenderType;"
                    + "Ljava/util/List;"
                    + "[I"
                    + "III"
                    + ")V"
    )
    private void resourcepackunbounded$submitPhysicalBlockModel(
            PoseStack poseStack,
            RenderType renderType,
            List<BlockStateModelPart> modelParts,
            int[] tintLayers,
            int light,
            int overlay,
            int color,
            Operation<Void> original
    ) {
        RuntimeHookAudit.record("blockModelCentralSubmit");
        RenderBindingAudit.blockModelCentralSubmission();
        SubmitNodeCollector collector = (SubmitNodeCollector) (Object) this;
        NonChunkBlockModelRenderShim.submit(
                collector,
                poseStack,
                renderType,
                modelParts,
                tintLayers,
                light,
                overlay,
                color,
                (target, pose, selectedType, parts, tints, packedLight, packedOverlay, packedColor) ->
                        original.call(
                                pose,
                                selectedType,
                                parts,
                                tints,
                                packedLight,
                                packedOverlay,
                                packedColor
                        )
        );
    }
}
