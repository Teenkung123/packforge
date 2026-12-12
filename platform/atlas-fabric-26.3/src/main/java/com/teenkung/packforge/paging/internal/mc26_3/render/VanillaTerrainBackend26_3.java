package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.CompatibilityManifest;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.ModCompatibilityState;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongConsumer;

public final class VanillaTerrainBackend26_3 implements TerrainBackendAdapter {

    private final LongConsumer rebuildRequester;
    private final AtomicLong generation = new AtomicLong(-1);
    private final AtomicLong routedQuads = new AtomicLong();
    private final AtomicLong staleOutputs = new AtomicLong();
    private final AtomicLong rebuildRequests = new AtomicLong();
    private final AtomicReference<String> lastFailure = new AtomicReference<>("");
    private volatile int pageCount = 1;

    public VanillaTerrainBackend26_3(LongConsumer rebuildRequester) {
        this.rebuildRequester = Objects.requireNonNull(rebuildRequester, "rebuildRequester");
    }

    @Override
    public String id() {
        return "vanilla_26_3";
    }

    @Override
    public TerrainBackendCapabilities capabilities() {
        return new TerrainBackendCapabilities(true, TranslucentTerrainStrategy.SINGLE_CANONICAL_PAGE, true);
    }

    @Override
    public AtlasPagingCapabilities pagingCapabilities() {
        return AtlasPagingCapabilities.dynamic(true, false);
    }

    @Override
    public BackendProbeResult probe(ModCompatibilityState mods, CompatibilityManifest manifest) {
        if (mods.loaded("sodium") || mods.rendererReplacementDetected()) {
            return BackendProbeResult.unsupported("A renderer replacement owns terrain rendering");
        }
        return BackendProbeResult.supported("Minecraft 26.3 vanilla terrain anchors");
    }

    @Override
    public void onAtlasSnapshotCommitted(AtlasPageSnapshot blocksSnapshot) {
        if (!blocksSnapshot.family().equals(AtlasFamilyRegistry.BLOCKS)) {
            throw new IllegalArgumentException("Vanilla terrain backend only accepts the blocks family");
        }
        generation.set(blocksSnapshot.generation());
        pageCount = blocksSnapshot.pages().size();
    }

    @Override
    public void requestFullTerrainRebuild(long requestedGeneration) {
        if (requestedGeneration != generation.get()) {
            staleOutputs.incrementAndGet();
            return;
        }
        rebuildRequests.incrementAndGet();
        rebuildRequester.accept(requestedGeneration);
    }

    public ByteBufferBuilder bufferFor(
            SectionBufferBuilderPack buffers,
            ChunkSectionLayer layer,
            TextureAtlasSprite sprite
    ) {
        int page = AtlasPageRegistry.instance().pageIndexOf(sprite.atlasLocation());
        if (page < 0) {
            page = 0;
        }
        if (layer == ChunkSectionLayer.TRANSLUCENT && page != 0) {
            String failure = "Translucent terrain sprite " + sprite.contents().name()
                    + " resolved to physical page " + page;
            lastFailure.set(failure);
            throw new IllegalStateException(failure);
        }
        routedQuads.incrementAndGet();
        return ((PageAwareSectionBufferBuilderPack) buffers)
                .resourcepackunbounded$getBuffer(layer, page);
    }

    public boolean acceptsCompiledGeneration(long compiledGeneration) {
        boolean current = compiledGeneration == generation.get();
        if (!current) {
            staleOutputs.incrementAndGet();
        }
        return current;
    }

    @Override
    public TerrainBackendDiagnostics diagnostics() {
        return new TerrainBackendDiagnostics(
                id(),
                generation.get(),
                pageCount,
                routedQuads.get(),
                staleOutputs.get(),
                rebuildRequests.get(),
                lastFailure.get()
        );
    }
}
