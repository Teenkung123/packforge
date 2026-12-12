package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision;
import com.teenkung.packforge.paging.internal.core.policy.FidelityState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class AtlasPageSnapshot {

    private final AtlasFamily family;
    private final long generation;
    private final List<PhysicalAtlasPage> pages;
    private final Map<Identifier, TextureAtlasSprite> logicalSprites;
    private final Map<Identifier, Integer> pageByTexture;
    private final long estimatedBytes;
    private final boolean fallbackApplied;
    private final String qualityDecision;
    private final List<ScaleDecision> scaleDecisions;
    private final FidelityState fidelityState;

    public AtlasPageSnapshot(
            AtlasFamily family,
            long generation,
            List<PhysicalAtlasPage> pages,
            Map<Identifier, TextureAtlasSprite> logicalSprites,
            long estimatedBytes,
            boolean fallbackApplied,
            String qualityDecision,
            List<ScaleDecision> scaleDecisions
    ) {
        this(family, generation, pages, logicalSprites, estimatedBytes, fallbackApplied,
                qualityDecision, scaleDecisions,
                scaleDecisions.isEmpty() ? FidelityState.LOSSLESS : FidelityState.SOURCE_SCALED);
    }

    public AtlasPageSnapshot(
            AtlasFamily family,
            long generation,
            List<PhysicalAtlasPage> pages,
            Map<Identifier, TextureAtlasSprite> logicalSprites,
            long estimatedBytes,
            boolean fallbackApplied,
            String qualityDecision,
            List<ScaleDecision> scaleDecisions,
            FidelityState fidelityState
    ) {
        this.family = Objects.requireNonNull(family, "family");
        if (generation < 0 || pages.isEmpty() || estimatedBytes < 0) {
            throw new IllegalArgumentException("Invalid atlas snapshot");
        }
        this.generation = generation;
        this.pages = List.copyOf(pages);
        this.logicalSprites = Map.copyOf(logicalSprites);
        this.estimatedBytes = estimatedBytes;
        this.fallbackApplied = fallbackApplied;
        this.qualityDecision = Objects.requireNonNull(qualityDecision, "qualityDecision");
        this.scaleDecisions = List.copyOf(scaleDecisions);
        this.fidelityState = Objects.requireNonNull(fidelityState, "fidelityState");
        if (fidelityState == FidelityState.LOSSLESS && !scaleDecisions.isEmpty()) {
            throw new IllegalArgumentException("A lossless snapshot cannot contain source scaling decisions");
        }
        this.pageByTexture = validateAndIndexPages();
        validateSprites();
    }

    public AtlasFamily family() {
        return family;
    }

    public long generation() {
        return generation;
    }

    public List<PhysicalAtlasPage> pages() {
        return pages;
    }

    public Map<Identifier, TextureAtlasSprite> logicalSprites() {
        return logicalSprites;
    }

    public long estimatedBytes() {
        return estimatedBytes;
    }

    public boolean fallbackApplied() {
        return fallbackApplied;
    }

    public String qualityDecision() {
        return qualityDecision;
    }

    public List<ScaleDecision> scaleDecisions() {
        return scaleDecisions;
    }

    public FidelityState fidelityState() {
        return fidelityState;
    }

    public boolean activePaged() {
        return pages.size() > 1;
    }

    public boolean containsTexture(Identifier textureId) {
        return pageByTexture.containsKey(textureId);
    }

    public int pageIndexOfTexture(Identifier textureId) {
        return pageByTexture.getOrDefault(textureId, -1);
    }

    public @Nullable TextureAtlasSprite logicalSprite(Identifier spriteId) {
        return logicalSprites.get(spriteId);
    }

    public PhysicalAtlasPage page(int pageIndex) {
        return pages.get(pageIndex);
    }

    private Map<Identifier, Integer> validateAndIndexPages() {
        Map<Identifier, Integer> index = new HashMap<>();
        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
            PhysicalAtlasPage page = pages.get(pageIndex);
            if (page.pageIndex() != pageIndex) {
                throw new IllegalArgumentException("Physical pages must be contiguous from zero");
            }
            if (!page.textureId().equals(family.pageTextureId(generation, pageIndex))) {
                throw new IllegalArgumentException("Unexpected physical texture ID for page " + pageIndex);
            }
            if (index.put(page.textureId(), pageIndex) != null) {
                throw new IllegalArgumentException("Duplicate physical texture ID");
            }
        }
        return Map.copyOf(index);
    }

    private void validateSprites() {
        for (Map.Entry<Identifier, TextureAtlasSprite> entry : logicalSprites.entrySet()) {
            TextureAtlasSprite sprite = entry.getValue();
            if (!entry.getKey().equals(sprite.contents().name())) {
                throw new IllegalArgumentException("Logical sprite key and contents name disagree");
            }
            if (!containsTexture(sprite.atlasLocation())) {
                throw new IllegalArgumentException("Logical sprite references an unknown physical page");
            }
        }
    }
}
