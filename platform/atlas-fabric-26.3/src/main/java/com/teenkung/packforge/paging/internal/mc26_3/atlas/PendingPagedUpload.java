package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PendingPagedUpload {

    private final PagedAtlasPlan plan;
    private final Map<Identifier, TextureAtlas> stagedAtlases = new LinkedHashMap<>();
    private final AtomicBoolean canonicalUploadSuccessful = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();

    public PendingPagedUpload(PagedAtlasPlan plan) {
        this.plan = Objects.requireNonNull(plan, "plan");
    }

    public PagedAtlasPlan plan() {
        return plan;
    }

    public synchronized void addStagedPage(Identifier id, TextureAtlas atlas) {
        if (closed.get() || stagedAtlases.put(id, atlas) != null) {
            throw new IllegalStateException("Physical atlas page was staged twice");
        }
    }

    public Map<Identifier, TextureAtlas> stagedAtlases() {
        return Map.copyOf(stagedAtlases);
    }

    public void markCanonicalUploadSuccessful() {
        canonicalUploadSuccessful.set(true);
    }

    public boolean canonicalUploadSuccessful() {
        return canonicalUploadSuccessful.get();
    }

    public boolean markClosed() {
        return closed.compareAndSet(false, true);
    }
}
