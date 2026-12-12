package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.api.RenderRoutePolicy;
import java.util.Optional;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Exact Minecraft 26.1 runtime companion to the loader-neutral planning advisor.
 * Implementations must also declare their sprites through an
 * {@code AtlasRenderRouteAdvisor} using {@link RenderRoutePolicy#CUSTOM_ADAPTER}.
 */
public interface AtlasRenderRouteAdapter26_3 {

    String adapterId();

    String version();

    String routeId();

    RenderRoutePolicy policy();

    String declaredTextureSlot();

    Optional<RenderType> retexture(
            RenderType original,
            TextureAtlasSprite physicalSprite,
            String declaredTextureSlot
    );
}
