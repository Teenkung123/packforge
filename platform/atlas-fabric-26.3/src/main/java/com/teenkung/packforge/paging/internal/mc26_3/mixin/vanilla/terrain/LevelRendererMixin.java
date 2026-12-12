package com.teenkung.packforge.paging.internal.mc26_3.mixin.vanilla.terrain;

import com.teenkung.packforge.paging.internal.mc26_3.render.PagedChunkRenderPlanner;
import com.teenkung.packforge.paging.internal.mc26_3.render.VanillaTerrainRuntime;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.util.Util;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {

    @Shadow
    @Final
    private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

    @Shadow
    @Final
    private OptionsRenderState optionsRenderState;

    @Shadow
    private @Nullable SectionRenderDispatcher sectionRenderDispatcher;

    @Inject(method = "prepareChunkRenders", at = @At("HEAD"), cancellable = true)
    private void resourcepackunbounded$preparePagedChunkRenders(
            Matrix4fc modelViewMatrix,
            boolean respectTranslucentOrder,
            CallbackInfoReturnable<ChunkSectionsToRender> callback
    ) {
        prepare(modelViewMatrix, respectTranslucentOrder, false, callback);
    }

    @Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"), cancellable = true)
    private void resourcepackunbounded$preparePagedChunkRendersIndirect(
            Matrix4fc modelViewMatrix,
            boolean respectTranslucentOrder,
            CallbackInfoReturnable<ChunkSectionsToRender> callback
    ) {
        prepare(modelViewMatrix, respectTranslucentOrder, true, callback);
    }

    private void prepare(
            Matrix4fc modelViewMatrix,
            boolean respectTranslucentOrder,
            boolean indirect,
            CallbackInfoReturnable<ChunkSectionsToRender> callback
    ) {
        SectionRenderDispatcher dispatcher = sectionRenderDispatcher;
        if (!VanillaTerrainRuntime.active() || dispatcher == null) {
            return;
        }
        callback.setReturnValue(new PagedChunkRenderPlanner().prepare(
                visibleSections,
                dispatcher,
                modelViewMatrix,
                Util.toMillis(optionsRenderState.chunkSectionFadeInTime),
                respectTranslucentOrder,
                indirect
        ));
    }
}
