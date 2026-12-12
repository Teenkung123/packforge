package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Objects;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.resources.Identifier;

/**
 * A physical page pass whose rendering semantics remain those of a canonical
 * Sodium pass. Iris classifies the compiled pipeline built from these delegated
 * semantics, while the page pass itself continues into draw setup so that
 * {@link #getAtlas()} binds the physical page.
 */
public final class PagedSodiumTerrainPass extends TerrainRenderPass {

    private final TerrainRenderPass semanticPass;
    private final int pageIndex;
    private final Identifier physicalTextureId;
    private final long generation;

    public PagedSodiumTerrainPass(
        TerrainRenderPass semanticPass,
        int pageIndex,
        Identifier physicalTextureId,
        long generation
    ) {
        super(
            opaqueLayer(semanticPass),
            false,
            semanticPass.supportsFragmentDiscard()
        );
        if (pageIndex <= 0) {
            throw new IllegalArgumentException("Paged Sodium passes are only valid for side pages");
        }
        this.semanticPass = Objects.requireNonNull(semanticPass, "semanticPass");
        this.pageIndex = pageIndex;
        this.physicalTextureId = Objects.requireNonNull(physicalTextureId, "physicalTextureId");
        this.generation = generation;
    }

    private static ChunkSectionLayer opaqueLayer(TerrainRenderPass semanticPass) {
        if (Objects.requireNonNull(semanticPass, "semanticPass").isTranslucent()) {
            throw new IllegalArgumentException("PagedSodiumTerrainPass does not support translucent semantics");
        }
        return ChunkSectionLayer.SOLID;
    }

    public TerrainRenderPass semanticPass() {
        return semanticPass;
    }

    public int pageIndex() {
        return pageIndex;
    }

    public Identifier physicalTextureId() {
        return physicalTextureId;
    }

    public long generation() {
        return generation;
    }

    @Override
    public boolean isTranslucent() {
        return false;
    }

    @Override
    public boolean supportsFragmentDiscard() {
        return semanticPass.supportsFragmentDiscard();
    }

    @Override
    public RenderPipeline getPipeline() {
        return semanticPass.getPipeline();
    }

    @Override
    public RenderTarget getTarget() {
        return semanticPass.getTarget();
    }

    @Override
    public GpuTextureView getAtlas() {
        return Minecraft.getInstance()
            .getTextureManager()
            .getTexture(physicalTextureId)
            .getTextureView();
    }
}
