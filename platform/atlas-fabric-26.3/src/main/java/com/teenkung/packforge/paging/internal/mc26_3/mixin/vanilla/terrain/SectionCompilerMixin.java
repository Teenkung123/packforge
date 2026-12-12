package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.terrain;

import com.teenkung.packforge.paging.internal.mc26_3.render.PagedSectionCompiler;
import com.teenkung.packforge.paging.internal.mc26_3.render.VanillaTerrainRuntime;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {

    @Shadow
    @Final
    private boolean ambientOcclusion;

    @Shadow
    @Final
    private boolean cutoutLeaves;

    @Shadow
    @Final
    private BlockStateModelSet blockModelSet;

    @Shadow
    @Final
    private FluidStateModelSet fluidModelSet;

    @Shadow
    @Final
    private BlockColors blockColors;

    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void resourcepackunbounded$compilePaged(
            SectionPos sectionPos,
            RenderSectionRegion region,
            VertexSorting vertexSorting,
            SectionBufferBuilderPack builders,
            CallbackInfoReturnable<SectionCompiler.Results> callback
    ) {
        if (!VanillaTerrainRuntime.active()) {
            return;
        }
        callback.setReturnValue(new PagedSectionCompiler(
                ambientOcclusion,
                cutoutLeaves,
                blockModelSet,
                fluidModelSet,
                blockColors
        ).compile(sectionPos, region, vertexSorting, builders));
    }
}
