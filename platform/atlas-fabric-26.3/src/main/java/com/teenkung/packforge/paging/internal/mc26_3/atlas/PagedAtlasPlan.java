package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision;
import com.teenkung.packforge.paging.internal.core.policy.FidelityState;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class PagedAtlasPlan {

    private final AtlasFamily family;
    private final AtlasQualityProfile quality;
    private final List<PhysicalAtlasPage> pages;
    private final SpriteLoader.Preparations logicalPreparations;
    private final Map<Identifier, TextureAtlasSprite> logicalSprites;
    private final long estimatedBytes;
    private final List<ScaleDecision> scaleDecisions;
    private final String mode;
    private final PagedAtlasMetrics metrics;
    private final FidelityState fidelityState;

    public PagedAtlasPlan(
            AtlasFamily family,
            AtlasQualityProfile quality,
            List<PhysicalAtlasPage> pages,
            SpriteLoader.Preparations logicalPreparations,
            Map<Identifier, TextureAtlasSprite> logicalSprites,
            long estimatedBytes,
            List<ScaleDecision> scaleDecisions,
            String mode,
            PagedAtlasMetrics metrics
    ) {
        this(family, quality, pages, logicalPreparations, logicalSprites, estimatedBytes,
                scaleDecisions, mode, metrics,
                scaleDecisions.isEmpty() ? FidelityState.LOSSLESS : FidelityState.SOURCE_SCALED);
    }

    public PagedAtlasPlan(
            AtlasFamily family,
            AtlasQualityProfile quality,
            List<PhysicalAtlasPage> pages,
            SpriteLoader.Preparations logicalPreparations,
            Map<Identifier, TextureAtlasSprite> logicalSprites,
            long estimatedBytes,
            List<ScaleDecision> scaleDecisions,
            String mode,
            PagedAtlasMetrics metrics,
            FidelityState fidelityState
    ) {
        this.family = Objects.requireNonNull(family, "family");
        this.quality = Objects.requireNonNull(quality, "quality");
        this.pages = List.copyOf(pages);
        this.logicalPreparations = Objects.requireNonNull(logicalPreparations, "logicalPreparations");
        this.logicalSprites = Map.copyOf(logicalSprites);
        this.estimatedBytes = estimatedBytes;
        this.scaleDecisions = List.copyOf(scaleDecisions);
        this.mode = Objects.requireNonNull(mode, "mode");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.fidelityState = Objects.requireNonNull(fidelityState, "fidelityState");
        if (fidelityState == FidelityState.LOSSLESS && !scaleDecisions.isEmpty()) {
            throw new IllegalArgumentException("A lossless plan cannot contain source scaling decisions");
        }
        validate();
    }

    public AtlasFamily family() {
        return family;
    }

    public AtlasQualityProfile quality() {
        return quality;
    }

    public List<PhysicalAtlasPage> pages() {
        return pages;
    }

    public PhysicalAtlasPage pageZero() {
        return pages.getFirst();
    }

    public List<PhysicalAtlasPage> extraPages() {
        return pages.subList(1, pages.size());
    }

    public SpriteLoader.Preparations logicalPreparations() {
        return logicalPreparations;
    }

    public Map<Identifier, TextureAtlasSprite> logicalSprites() {
        return logicalSprites;
    }

    public long estimatedBytes() {
        return estimatedBytes;
    }

    public List<ScaleDecision> scaleDecisions() {
        return scaleDecisions;
    }

    public String mode() {
        return mode;
    }

    public PagedAtlasMetrics metrics() {
        return metrics;
    }

    public FidelityState fidelityState() {
        return fidelityState;
    }

    public AtlasPageSnapshot snapshot(long generation) {
        return new AtlasPageSnapshot(
                family,
                generation,
                pages,
                logicalSprites,
                estimatedBytes,
                !fidelityState.lossless(),
                mode,
                scaleDecisions,
                fidelityState
        );
    }

    private void validate() {
        if (pages.isEmpty() || estimatedBytes < 0) {
            throw new IllegalArgumentException("A paged atlas plan needs physical pages");
        }
        if (!pages.getFirst().textureId().equals(family.canonicalTextureId())) {
            throw new IllegalArgumentException("Page zero must keep the canonical atlas texture ID");
        }
        if (!logicalPreparations.regions().equals(logicalSprites)) {
            throw new IllegalArgumentException("Logical preparations must contain every logical sprite");
        }
    }
}
