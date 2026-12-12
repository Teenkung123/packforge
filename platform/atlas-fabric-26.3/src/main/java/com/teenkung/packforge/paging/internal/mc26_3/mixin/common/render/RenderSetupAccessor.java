package com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.Map;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {

    @Accessor("pipeline")
    RenderPipeline resourcepackunbounded$getPipeline();

    @Accessor("oitPipelineSet")
    @Nullable OitPipelineSet resourcepackunbounded$getOitPipelineSet();

    @Accessor("textures")
    Map<String, ?> resourcepackunbounded$getTextures();

    @Accessor("textureTransform")
    TextureTransform resourcepackunbounded$getTextureTransform();

    @Accessor("outlineProperty")
    RenderSetup.OutlineProperty resourcepackunbounded$getOutlineProperty();

    @Accessor("outlineTextureName")
    @Nullable String resourcepackunbounded$getOutlineTextureName();

    @Accessor("useLightmap")
    boolean resourcepackunbounded$usesLightmap();

    @Accessor("useOverlay")
    boolean resourcepackunbounded$usesOverlay();

    @Accessor("affectsCrumbling")
    boolean resourcepackunbounded$affectsCrumbling();

    @Accessor("sortOnUpload")
    boolean resourcepackunbounded$sortsOnUpload();

    @Accessor("layeringTransform")
    LayeringTransform resourcepackunbounded$getLayeringTransform();

    @Accessor("forceSolidModelPhase")
    boolean resourcepackunbounded$forcesSolidModelPhase();
}
