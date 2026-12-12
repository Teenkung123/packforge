package com.teenkung.packforge.paging.internal.mc26_3.compat.iris.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.irisshaders.iris.pipeline.IrisPipelines;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.pipeline.programs.ShaderKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Iris 1.11.7 classifies Sodium terrain from the compiled pipeline namespace,
 * blending state, and shader defines. Paged passes deliberately preserve the
 * canonical Sodium pipeline inputs, so verify that Iris resolves those inputs
 * instead of rewriting the physical pass object.
 */
@Mixin(value = IrisPipelines.class, remap = false)
public abstract class IrisSodiumProgramsMixin {

    @Inject(
        method = "getPipeline(Lnet/irisshaders/iris/pipeline/IrisRenderingPipeline;"
            + "Lcom.mojang.renderpearl.api.pipeline/RenderPipeline;)"
            + "Lnet/irisshaders/iris/pipeline/programs/ShaderKey;",
        at = @At("RETURN")
    )
    private static void resourcepackunbounded$verifySodiumPipelineClassification(
        IrisRenderingPipeline pipeline,
        RenderPipeline shader,
        CallbackInfoReturnable<ShaderKey> callback
    ) {
        if (!shader.getLocation().getNamespace().contains("sodium")) {
            return;
        }
        RuntimeHookAudit.record("irisSemanticPipelineHook");
        if (callback.getReturnValue() == null) {
            throw new IllegalStateException("Iris did not classify a Sodium terrain pipeline");
        }
    }
}
