package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.api.RenderRoutePolicy;
import com.teenkung.packforge.paging.internal.core.control.PlanningControl;
import com.teenkung.packforge.paging.internal.core.packing.AtlasPageShape;
import com.teenkung.packforge.paging.internal.core.packing.PageLayout;
import com.teenkung.packforge.paging.internal.core.packing.Placement;
import com.teenkung.packforge.paging.internal.core.packing.RectangleSpec;
import com.teenkung.packforge.paging.internal.core.policy.FallbackPlanner;
import com.teenkung.packforge.paging.internal.core.policy.FidelityPolicy;
import com.teenkung.packforge.paging.internal.core.policy.FidelityState;
import com.teenkung.packforge.paging.internal.core.policy.LosslessAtlasPlanner;
import com.teenkung.packforge.paging.internal.core.policy.LosslessPlanningResult;
import com.teenkung.packforge.paging.internal.core.policy.MemoryEstimator;
import com.teenkung.packforge.paging.internal.core.policy.OptionalMemoryBudget;
import com.teenkung.packforge.paging.internal.core.policy.PageBudget;
import com.teenkung.packforge.paging.internal.core.policy.PlannerMetrics;
import com.teenkung.packforge.paging.internal.core.policy.QualityProfile;
import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision;
import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision.SpritePriority;
import com.teenkung.packforge.paging.internal.mc26_3.config.EffectiveResourcePackUnboundedConfig;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.AtlasFallbackException;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.AtlasLosslessException;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.SpriteContentsScaler;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.TranslucentSinglePageOverflowException;
import com.teenkung.packforge.paging.internal.mc26_3.packing.PhysicalPageLayout;
import com.teenkung.packforge.paging.internal.mc26_3.packing.PhysicalPageLayoutAdapter;
import com.teenkung.packforge.paging.internal.mc26_3.packing.VanillaMipSelector;
import com.teenkung.packforge.paging.internal.mc26_3.packing.VanillaSpriteFootprint;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class PagedAtlasPlanner {
    private static final Set<Identifier> CANONICAL_NON_CHUNK_BLOCK_SPRITES = Set.of(
            Identifier.withDefaultNamespace("block/fire_0"),
            Identifier.withDefaultNamespace("block/fire_1")
    );

    private final FallbackPlanner fallbackPlanner = new FallbackPlanner();
    private final LosslessAtlasPlanner losslessPlanner = new LosslessAtlasPlanner();
    private final SpriteContentsScaler scaler = new SpriteContentsScaler();
    private final MemoryEstimator memoryEstimator = new MemoryEstimator();

    static AtlasPageShape pageShapeFor(AtlasFamily family, int mipLevel) {
        return family.terrainFamily() && family.mipmapped() && mipLevel > 0
                ? AtlasPageShape.UNIFORM_SQUARE
                : AtlasPageShape.TRIMMED_RECTANGULAR;
    }

    private static void validatePhysicalPageShape(
            AtlasPageShape pageShape, List<PhysicalPageLayout> layouts
    ) {
        if (pageShape != AtlasPageShape.UNIFORM_SQUARE) {
            return;
        }
        int edge = layouts.getFirst().width();
        for (PhysicalPageLayout layout : layouts) {
            if (layout.width() != edge || layout.height() != edge
                    || Integer.bitCount(edge) != 1) {
                throw new IllegalStateException("Mipmapped terrain pages must have one uniform square edge");
            }
        }
    }

    /**
     * Conservative preflight lower bound at the configured minimum sprite edge.
     * It is used only to reserve memory for families that have not been planned yet.
     */
    public long minimumMemoryReservationBytes(
            DecodedAtlasInput input,
            EffectiveResourcePackUnboundedConfig config,
            int requestedAnisotropyBit
    ) {
        VanillaMipSelector.Selection mipSelection =
                VanillaMipSelector.select(input.sprites().values(), input.requestedMipLevel());
        long bytes = 0L;
        for (SpriteContents sprite : input.sprites().values()) {
            int width = sprite.width();
            int height = sprite.height();
            int slotWidth = VanillaSpriteFootprint.slotDimension(
                    width, mipSelection.mipLevel(), requestedAnisotropyBit);
            int slotHeight = VanillaSpriteFootprint.slotDimension(
                    height, mipSelection.mipLevel(), requestedAnisotropyBit);
            bytes = Math.addExact(bytes,
                    memoryEstimator.estimatePageBytes(slotWidth, slotHeight, mipSelection.mipLevel()));
        }
        int missingSlot = VanillaSpriteFootprint.slotDimension(
                16, mipSelection.mipLevel(), requestedAnisotropyBit);
        return Math.max(bytes,
                memoryEstimator.estimatePageBytes(missingSlot, missingSlot, mipSelection.mipLevel()));
    }

    public PagedAtlasPlan plan(
            DecodedAtlasInput input,
            long generation,
            EffectiveResourcePackUnboundedConfig config,
            int requestedAnisotropyBit,
            long availableMemoryBytes,
            boolean terrainPagingAvailable,
            AtlasIntegrationSnapshot integrations,
            FluidSpriteDiscoveryCache.Snapshot fluidSprites
    ) {
        return plan(input, generation, config, requestedAnisotropyBit, availableMemoryBytes, terrainPagingAvailable,
                integrations, fluidSprites, PlanningControl.unlimited());
    }

    public PagedAtlasPlan plan(
            DecodedAtlasInput input,
            long generation,
            EffectiveResourcePackUnboundedConfig config,
            int requestedAnisotropyBit,
            long availableMemoryBytes,
            boolean terrainPagingAvailable,
            AtlasIntegrationSnapshot integrations,
            FluidSpriteDiscoveryCache.Snapshot fluidSprites,
            PlanningControl control
    ) {
        OptionalMemoryBudget memoryBudget = availableMemoryBytes > 0
                ? OptionalMemoryBudget.explicit(availableMemoryBytes)
                : OptionalMemoryBudget.driverManaged();
        return plan(input, generation, config, requestedAnisotropyBit, memoryBudget,
                terrainPagingAvailable, 0, integrations, fluidSprites, TerrainSemanticUsageSnapshot.bootstrap(), control);
    }

    public PagedAtlasPlan plan(
            DecodedAtlasInput input,
            long generation,
            EffectiveResourcePackUnboundedConfig config,
            int requestedAnisotropyBit,
            OptionalMemoryBudget memoryBudget,
            boolean terrainPagingAvailable,
            int backendPageCeiling,
            AtlasIntegrationSnapshot integrations,
            FluidSpriteDiscoveryCache.Snapshot fluidSprites,
            PlanningControl control
    ) {
        return plan(input, generation, config, requestedAnisotropyBit, memoryBudget, terrainPagingAvailable,
                backendPageCeiling, integrations, fluidSprites, TerrainSemanticUsageSnapshot.bootstrap(), control);
    }

    public PagedAtlasPlan plan(
            DecodedAtlasInput input, long generation, EffectiveResourcePackUnboundedConfig config,
            int requestedAnisotropyBit, OptionalMemoryBudget memoryBudget, boolean terrainPagingAvailable,
            int backendPageCeiling, AtlasIntegrationSnapshot integrations,
            FluidSpriteDiscoveryCache.Snapshot fluidSprites, TerrainSemanticUsageSnapshot semanticUsage,
            PlanningControl control
    ) {
        long plannerStartedNanos = System.nanoTime();
        control.checkDeadline();
        int maximumEdge = config.pages().effectiveMaxPageEdge(input.hardwareMaximumEdge());
        VanillaMipSelector.Selection mipSelection =
                VanillaMipSelector.select(input.sprites().values(), input.requestedMipLevel());
        List<FallbackPlanner.SpriteCandidate> candidates =
                candidates(input, mipSelection.mipLevel(), requestedAnisotropyBit,
                        terrainPagingAvailable, config, integrations, fluidSprites, semanticUsage);
        AtlasPageShape pageShape = pageShapeFor(input.family(), mipSelection.mipLevel());
        enforceCanonicalTranslucentFeasibility(
                candidates, maximumEdge, config, memoryBudget, control, semanticUsage, pageShape);
        int missingSlot = VanillaSpriteFootprint.slotDimension(
                16, mipSelection.mipLevel(), requestedAnisotropyBit);
        LosslessPlanningResult lossless = losslessPlanner.plan(
                candidates.stream().map(FallbackPlanner.SpriteCandidate::rectangle).toList(),
                new LosslessAtlasPlanner.Settings(
                        maximumEdge,
                        config.pages().maxPagesPerAtlas(),
                        backendPageCeiling,
                        memoryBudget,
                        config.pages().requirePowerOfTwoDimensions(),
                        config.pages().packingAttempts(),
                        LosslessAtlasPlanner.DEFAULT_INTERNAL_MAXIMUM_PAGES,
                        missingSlot,
                        missingSlot,
                        pageShape
                ),
                control
        );
        FallbackPlanner.Plan corePlan;
        FidelityState selectedFidelity;
        if (lossless.successful()) {
            corePlan = new FallbackPlanner.Plan(
                    true,
                    new QualityProfile(mipSelection.mipLevel(), requestedAnisotropyBit),
                    lossless.packingResult(),
                    Map.of(),
                    List.of(),
                    false,
                    "",
                    new PlannerMetrics(control.elapsedNanos(), lossless.packingAttempts(), 0, 0)
            );
            selectedFidelity = FidelityState.LOSSLESS;
        } else if (config.quality().fidelityPolicy() == FidelityPolicy.STRICT_LOSSLESS) {
            throw new AtlasLosslessException(input.family().id().toString(),
                    lossless.failureReason().orElseThrow());
        } else {
            long lossyMemoryBytes = memoryBudget.explicitBytes().orElse(Long.MAX_VALUE / 4);
            int lossyPageLimit = config.pages().maxPagesPerAtlas() > 0
                    ? config.pages().maxPagesPerAtlas()
                    : LosslessAtlasPlanner.DEFAULT_INTERNAL_MAXIMUM_PAGES;
            if (backendPageCeiling > 0) {
                lossyPageLimit = Math.min(lossyPageLimit, backendPageCeiling);
            }
            FallbackPlanner.Settings settings = new FallbackPlanner.Settings(
                    mipSelection.mipLevel(),
                    requestedAnisotropyBit,
                    config.quality().fidelityPolicy() == FidelityPolicy.SURVIVAL ? 0 : mipSelection.mipLevel(),
                    config.lossyFallback().minimumSpriteEdge(),
                    true,
                    config.performance().plannerMaxCorrectionRounds(),
                    config.performance().packingTargetOccupancyPermille()
            );
            PageBudget budget = new PageBudget(
                    maximumEdge,
                    lossyPageLimit,
                    lossyMemoryBytes,
                    config.pages().requirePowerOfTwoDimensions(),
                    config.pages().packingAttempts(),
                    missingSlot,
                    missingSlot,
                    pageShape
            );
            corePlan = fallbackPlanner.plan(candidates, budget, settings, control);
            if (!corePlan.successful()) {
                throw new AtlasFallbackException(input.family().id() + ": lossless="
                        + lossless.failureReason().orElseThrow().code()
                        + "; lossy=" + corePlan.failureReason());
            }
            selectedFidelity = !corePlan.scaleDecisions().isEmpty()
                    ? FidelityState.SOURCE_SCALED
                    : corePlan.qualityProfile().mipLevel() < mipSelection.mipLevel()
                    ? FidelityState.MIP_REDUCED
                    : FidelityState.FILTERING_REDUCED;
        }

        long scaleStartedNanos = System.nanoTime();
        applyScaleDivisors(input, corePlan.scaleDivisors(),
                config.lossyFallback().resampleFilter(), control);
        long scaleDurationNanos = System.nanoTime() - scaleStartedNanos;
        try {
            validatePostScaleBlockSemantics(
                    input,
                    corePlan,
                    candidates,
                    terrainPagingAvailable,
                    control
            );
            long physicalStartedNanos = System.nanoTime();
            PagedAtlasMetrics metrics = metrics(
                    candidates,
                    corePlan,
                    config.lossyFallback().minimumSpriteEdge(),
                    scaleDurationNanos,
                    System.nanoTime() - plannerStartedNanos,
                    0L
            );
            PagedAtlasPlan plan = constructPhysicalPlan(
                    input, generation, config, corePlan, maximumEdge, control, metrics);
            PagedAtlasMetrics completedMetrics = metrics(
                    candidates,
                    corePlan,
                    config.lossyFallback().minimumSpriteEdge(),
                    scaleDurationNanos,
                    System.nanoTime() - plannerStartedNanos,
                    System.nanoTime() - physicalStartedNanos
            );
            plan = new PagedAtlasPlan(
                    plan.family(), plan.quality(), plan.pages(), plan.logicalPreparations(),
                    plan.logicalSprites(), plan.estimatedBytes(), plan.scaleDecisions(),
                    plan.mode(), completedMetrics, input.hasScaledSource() ? FidelityState.SOURCE_SCALED : selectedFidelity);
            PagedAtlasPlan auditedPlan = plan;
            plan.logicalSprites().forEach((spriteId, sprite) -> {
                int assignedPage = java.util.stream.IntStream.range(0, auditedPlan.pages().size())
                        .filter(index -> auditedPlan.pages().get(index).textureId().equals(sprite.atlasLocation()))
                        .findFirst()
                        .orElseThrow();
                com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime.record(
                        com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAudit.RouteStage.PLAN_ASSIGNED,
                        spriteId.toString(),
                        assignedPage,
                        sprite.atlasLocation().toString(),
                        input.family().terrainFamily() ? "terrain" : "atlas",
                        "lossless physical placement assigned"
                );
            });
            if (memoryBudget.explicitBytes().isPresent()
                    && plan.estimatedBytes() > memoryBudget.explicitBytes().getAsLong()) {
                throw new AtlasFallbackException(input.family().id()
                        + ": physical page missing-sprite reservations exceed the remaining memory budget");
            }
            input.transferOwnership();
            return plan;
        } catch (RuntimeException failure) {
            input.close();
            throw failure;
        }
    }

    private PagedAtlasPlan constructPhysicalPlan(
            DecodedAtlasInput input,
            long generation,
            EffectiveResourcePackUnboundedConfig config,
            FallbackPlanner.Plan corePlan,
            int maximumEdge,
            PlanningControl control,
            PagedAtlasMetrics metrics
    ) {
        AtlasQualityProfile quality = AtlasQualityProfile.fromCore(
                corePlan.qualityProfile(),
                !corePlan.scaleDecisions().isEmpty()
        );
        Identifier missingId = MissingTextureAtlasSprite.getLocation();
        int missingSlotWidth = VanillaSpriteFootprint.slotDimension(16, quality.mipLevel(), quality.anisotropyBit());
        int missingSlotHeight = missingSlotWidth;
        List<PhysicalPageLayout> layouts = corePlan.packingResult().pages().stream()
                .map(layout -> PhysicalPageLayoutAdapter.adapt(
                        layout,
                        layout.pageIndex(),
                        missingSlotWidth,
                        missingSlotHeight,
                        maximumEdge,
                        config.pages().requirePowerOfTwoDimensions()
                ))
                .toList();

        validatePhysicalPageShape(pageShapeFor(input.family(), quality.mipLevel()), layouts);

        Map<Identifier, SpriteContents> contents = input.sprites();
        List<SpriteContents> additionalMissingContents = new ArrayList<>();
        Map<Integer, Map<Identifier, TextureAtlasSprite>> physicalSprites = new LinkedHashMap<>();
        Map<Identifier, TextureAtlasSprite> logicalSprites = new LinkedHashMap<>();
        for (PhysicalPageLayout layout : layouts) {
            PageLayout packed = layout.packedLayout();
            Identifier pageTextureId = input.family().pageTextureId(generation, packed.pageIndex());
            Map<Identifier, TextureAtlasSprite> pageSprites = new LinkedHashMap<>();
            for (Placement placement : packed.placements()) {
                Identifier spriteId = Identifier.parse(placement.id().toString());
                SpriteContents spriteContents = contents.get(spriteId);
                if (spriteContents == null) {
                    throw new IllegalStateException("Packing result references missing contents: " + spriteId);
                }
                TextureAtlasSprite sprite = new PagedTextureAtlasSprite(
                        input.family(),
                        generation,
                        packed.pageIndex(),
                        pageTextureId,
                        spriteContents,
                        layout.width(),
                        layout.height(),
                        placement.x(),
                        placement.y(),
                        placement.padding()
                );
                pageSprites.put(spriteId, sprite);
                if (logicalSprites.put(spriteId, sprite) != null) {
                    throw new IllegalStateException("Logical sprite was placed more than once: " + spriteId);
                }
            }
            if (packed.pageIndex() > 0) {
                SpriteContents pageMissing = MissingTextureAtlasSprite.create();
                additionalMissingContents.add(pageMissing);
                TextureAtlasSprite missingSprite = new PagedTextureAtlasSprite(
                        input.family(),
                        generation,
                        packed.pageIndex(),
                        pageTextureId,
                        pageMissing,
                        layout.width(),
                        layout.height(),
                        layout.missingX(),
                        layout.missingY(),
                        quality.padding()
                );
                pageSprites.put(missingId, missingSprite);
            }
            physicalSprites.put(packed.pageIndex(), pageSprites);
        }

        TextureAtlasSprite logicalMissing = logicalSprites.get(missingId);
        if (logicalMissing == null || !logicalMissing.atlasLocation().equals(input.family().canonicalTextureId())) {
            additionalMissingContents.forEach(SpriteContents::close);
            throw new IllegalStateException("Page zero does not contain the canonical missing texture");
        }

        Set<SpriteContents> mipContents = Collections.newSetFromMap(new IdentityHashMap<>());
        mipContents.addAll(contents.values());
        mipContents.addAll(additionalMissingContents);
        CompletableFuture<Void> readyForAllUploads = CompletableFuture.runAsync(() -> {
            for (SpriteContents sprite : mipContents) {
                control.checkDeadline();
                sprite.increaseMipLevel(quality.mipLevel());
            }
        }, input.executor());

        List<PhysicalAtlasPage> pages = new ArrayList<>();
        for (PhysicalPageLayout layout : layouts) {
            Map<Identifier, TextureAtlasSprite> regions = physicalSprites.get(layout.packedLayout().pageIndex());
            TextureAtlasSprite pageMissing = regions.get(missingId);
            SpriteLoader.Preparations preparations = new SpriteLoader.Preparations(
                    layout.width(),
                    layout.height(),
                    quality.mipLevel(),
                    pageMissing,
                    Map.copyOf(regions),
                    readyForAllUploads
            );
            pages.add(new PhysicalAtlasPage(
                    layout.packedLayout().pageIndex(),
                    input.family().pageTextureId(generation, layout.packedLayout().pageIndex()),
                    layout.width(),
                    layout.height(),
                    preparations
            ));
        }

        PhysicalAtlasPage pageZero = pages.getFirst();
        SpriteLoader.Preparations logicalPreparations = new SpriteLoader.Preparations(
                pageZero.width(),
                pageZero.height(),
                quality.mipLevel(),
                logicalMissing,
                Map.copyOf(logicalSprites),
                readyForAllUploads
        );
        long estimatedBytes = pages.stream().mapToLong(page ->
                memoryEstimator.estimatePageBytes(page.width(), page.height(), quality.mipLevel())
        ).sum();
        String mode = pages.size() == 1
                ? (quality.selectivelyScaled() ? "bounded-single-page-fallback" : "single")
                : (input.family().terrainFamily() ? "paged-terrain" : "paged");
        return new PagedAtlasPlan(
                input.family(),
                quality,
                pages,
                logicalPreparations,
                logicalSprites,
                estimatedBytes,
                corePlan.scaleDecisions(),
                mode,
                metrics
        );
    }

    private static PagedAtlasMetrics metrics(
            List<FallbackPlanner.SpriteCandidate> candidates,
            FallbackPlanner.Plan corePlan,
            int minimumSpriteEdge,
            long scaleDurationNanos,
            long plannerDurationNanos,
            long physicalPlanDurationNanos
    ) {
        long rawArea = candidates.stream().mapToLong(candidate ->
                (long) candidate.rectangle().width() * candidate.rectangle().height()).sum();
        long slotArea = candidates.stream().mapToLong(candidate -> candidate.rectangle().slotArea()).sum();
        long pinnedCount = candidates.stream()
                .filter(candidate -> candidate.rectangle().pinnedToPageZero()).count();
        long pinnedArea = candidates.stream()
                .filter(candidate -> candidate.rectangle().pinnedToPageZero())
                .mapToLong(candidate -> candidate.rectangle().slotArea()).sum();
        long coherenceUnits = candidates.stream()
                .map(candidate -> candidate.rectangle().coherenceGroup())
                .filter(Objects::nonNull)
                .distinct()
                .count();
        long eligibleSteps = candidates.stream().mapToLong(candidate -> {
            int edge = Math.min(candidate.rectangle().width(), candidate.rectangle().height());
            int steps = 0;
            while (edge / 2 >= minimumSpriteEdge) {
                edge /= 2;
                steps++;
            }
            return steps;
        }).sum();
        long usedArea = corePlan.packingResult().placements().values().stream()
                .mapToLong(placement -> (long) placement.slotWidth() * placement.slotHeight()).sum();
        return new PagedAtlasMetrics(
                rawArea,
                slotArea,
                pinnedCount,
                pinnedArea,
                coherenceUnits,
                eligibleSteps,
                corePlan.metrics().packCalls(),
                usedArea,
                corePlan.packingResult().allocatedTexelArea(),
                corePlan.metrics().selectedScaleSteps(),
                corePlan.scaleDivisors().values().stream().filter(divisor -> divisor > 1).count(),
                scaleDurationNanos,
                plannerDurationNanos,
                physicalPlanDurationNanos
        );
    }

    private void applyScaleDivisors(DecodedAtlasInput input, Map<ResourceKey, Integer> scaleDivisors,
                                    String resampleFilter, PlanningControl control) {
        scaleDivisors.entrySet().stream()
                .filter(entry -> entry.getValue() > 1)
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    control.checkDeadline();
                    Identifier id = Identifier.parse(entry.getKey().toString());
                    SpriteContents source = input.sprites().get(id);
                    if (source == null) {
                        throw new IllegalStateException("Scale decision references an unknown sprite: " + id);
                    }
                    input.replace(id, scaler.scale(source, entry.getValue(), resampleFilter));
                });
    }

    /**
     * Scaling occurs after the core policy chose pages. Verify that resize did
     * not create intermediate alpha which would make a side-page terrain sprite
     * unsafe. This is intentionally before any physical atlas upload.
     */
    private void validatePostScaleBlockSemantics(
            DecodedAtlasInput input,
            FallbackPlanner.Plan corePlan,
            List<FallbackPlanner.SpriteCandidate> candidates,
            boolean terrainPagingAvailable,
            PlanningControl control
    ) {
        if (!input.family().equals(AtlasFamilyRegistry.BLOCKS) || !terrainPagingAvailable) {
            return;
        }
        Set<ResourceKey> requiredPageZero = candidates.stream()
                .filter(candidate -> candidate.rectangle().pinnedToPageZero())
                .map(candidate -> candidate.rectangle().id())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        for (Map.Entry<ResourceKey, Placement> entry : corePlan.packingResult().placements().entrySet()) {
            control.checkDeadline();
            if (entry.getValue().pageIndex() == 0) {
                continue;
            }
            if (requiredPageZero.contains(entry.getKey())) {
                throw new AtlasFallbackException(
                        "blocks: a page-zero-pinned sprite was assigned to terrain side page: " + entry.getKey()
                );
            }
            // Alpha class does not erase physical page identity. The selected
            // terrain adapter must route every render layer to the sprite's
            // physical texture; runtime binding audits fail the transaction
            // path if an adapter cannot do so.
        }
    }

    private static List<FallbackPlanner.SpriteCandidate> candidates(
            DecodedAtlasInput input,
            int mipLevel,
            int anisotropyBit,
            boolean terrainPagingAvailable,
            EffectiveResourcePackUnboundedConfig config,
            AtlasIntegrationSnapshot integrations,
            FluidSpriteDiscoveryCache.Snapshot fluidSprites,
            TerrainSemanticUsageSnapshot semanticUsage
    ) {
        List<FallbackPlanner.SpriteCandidate> candidates = new ArrayList<>();
        for (SpriteContents sprite : input.sprites().values()) {
            Identifier id = sprite.name();
            boolean missing = id.equals(MissingTextureAtlasSprite.getLocation());
            boolean translucent = sprite.transparency().hasTranslucent();
            boolean fluid = fluidSprites.contains(id);
            boolean semanticTranslucent =
                    semanticUsage.requiresCanonicalTranslucentPage(id, sprite);
            ResourceKey resourceKey = ResourceKey.parse(id.toString());
            AtlasIntegrationSnapshot.RouteAdvice routeAdvice =
                    integrations.routeAdvice(input.family(), resourceKey);
            boolean routePin = routeAdvice != null
                    && routeAdvice.declaration().policy() == RenderRoutePolicy.PIN_PAGE_ZERO;
            boolean configuredPin = config.blocks().additionalPinnedSprites().contains(id.toString())
                    || integrations.pins(input.family()).contains(resourceKey)
                    || routePin;
            boolean blocks = input.family().equals(AtlasFamilyRegistry.BLOCKS);
            boolean canonicalNonChunkPin = blocks && requiresCanonicalNonChunkPage(id);
            boolean pinned = requiresPageZero(
                    missing,
                    blocks,
                    terrainPagingAvailable,
                    configuredPin || canonicalNonChunkPin,
                    fluid || semanticTranslucent
            );
            String group = config.lossyFallback().preserveModelTextureGroups()
                    ? integrations.coherenceGroup(input.family(), resourceKey)
                    : null;
            if (group == null && routeAdvice != null
                    && routeAdvice.declaration().coherentSprites().contains(resourceKey)) {
                group = "render-route:" + routeAdvice.advisorId()
                        + ":" + routeAdvice.declaration().routeId();
            }
            if (group == null && fluid) {
                group = "resourcepackunbounded:fluid";
            }
            SpritePriority priority = priority(
                    input.family(),
                    sprite,
                    missing,
                    configuredPin || canonicalNonChunkPin,
                    translucent || fluid
            );
            RectangleSpec rectangle = VanillaSpriteFootprint.create(
                    resourceKey,
                    sprite.width(),
                    sprite.height(),
                    mipLevel,
                    anisotropyBit,
                    pinned,
                    group,
                    priority.weight(),
                    Math.max(1.0, (double) sprite.width() * sprite.height())
            );
            candidates.add(new FallbackPlanner.SpriteCandidate(
                    rectangle,
                    priority,
                    input.hardwareMaximumEdge()
            ));
        }
        candidates.sort(java.util.Comparator
                .comparing((FallbackPlanner.SpriteCandidate c) -> !c.rectangle().pinnedToPageZero())
                .thenComparing(c -> c.rectangle().id()));
        return candidates;
    }

    static boolean requiresCanonicalNonChunkPage(Identifier spriteId) {
        return CANONICAL_NON_CHUNK_BLOCK_SPRITES.contains(spriteId);
    }

    static boolean requiresPageZero(
            boolean missing,
            boolean blocks,
            boolean terrainPagingAvailable,
            boolean configuredPin,
            boolean fluidOrSemanticTranslucent
    ) {
        return missing || (blocks && (
                !terrainPagingAvailable
                        || configuredPin
                        || fluidOrSemanticTranslucent
        ));
    }

    private void enforceCanonicalTranslucentFeasibility(
            List<FallbackPlanner.SpriteCandidate> candidates, int edge, EffectiveResourcePackUnboundedConfig config,
            OptionalMemoryBudget memoryBudget, PlanningControl control, TerrainSemanticUsageSnapshot semanticUsage,
            AtlasPageShape pageShape) {
        Set<String> pinnedGroups = new HashSet<>();
        for (FallbackPlanner.SpriteCandidate candidate : candidates) {
            RectangleSpec rectangle = candidate.rectangle();
            if (rectangle.pinnedToPageZero() && rectangle.coherenceGroup() != null) {
                pinnedGroups.add(rectangle.coherenceGroup());
            }
        }
        List<FallbackPlanner.SpriteCandidate> mandatory = candidates.stream()
                .filter(candidate -> candidate.rectangle().pinnedToPageZero()
                        || (candidate.rectangle().coherenceGroup() != null
                        && pinnedGroups.contains(candidate.rectangle().coherenceGroup())))
                .toList();
        if (mandatory.isEmpty() || config.quality().fidelityPolicy() != FidelityPolicy.STRICT_LOSSLESS) return;
        LosslessPlanningResult result = losslessPlanner.plan(
                mandatory.stream().map(FallbackPlanner.SpriteCandidate::rectangle).toList(),
                new LosslessAtlasPlanner.Settings(edge, 1, 1, memoryBudget,
                        config.pages().requirePowerOfTwoDimensions(), config.pages().packingAttempts(),
                        LosslessAtlasPlanner.DEFAULT_INTERNAL_MAXIMUM_PAGES, 1, 1, pageShape), control);
        if (result.successful()) return;
        long area = mandatory.stream().mapToLong(c -> c.rectangle().slotArea()).sum();
        long fluidCount = mandatory.stream().filter(c -> {
            TerrainSpriteUsage usage = semanticUsage.usage(Identifier.parse(c.rectangle().id().toString()));
            return usage != null && usage.fluid();
        }).count();
        long fluidArea = mandatory.stream().filter(c -> {
            TerrainSpriteUsage usage = semanticUsage.usage(Identifier.parse(c.rectangle().id().toString()));
            return usage != null && usage.fluid();
        }).mapToLong(c -> c.rectangle().slotArea()).sum();
        long forcedOrPinnedCount = mandatory.stream()
                .filter(c -> c.priority() == SpritePriority.USER_OR_API_PINNED)
                .count();
        long forcedOrPinnedArea = mandatory.stream()
                .filter(c -> c.priority() == SpritePriority.USER_OR_API_PINNED)
                .mapToLong(c -> c.rectangle().slotArea())
                .sum();
        long conservativeCount = mandatory.stream().filter(c -> {
            TerrainSpriteUsage usage = semanticUsage.usage(Identifier.parse(c.rectangle().id().toString()));
            return usage != null && (usage.wholeSpriteConservative() || usage.unknownCustomGeometry());
        }).count();
        long conservativeArea = mandatory.stream().filter(c -> {
            TerrainSpriteUsage usage = semanticUsage.usage(Identifier.parse(c.rectangle().id().toString()));
            return usage != null && (usage.wholeSpriteConservative() || usage.unknownCustomGeometry());
        }).mapToLong(c -> c.rectangle().slotArea()).sum();
        throw new TranslucentSinglePageOverflowException(
                new TranslucentSinglePageOverflowException.Metrics(edge, mandatory.size(), area, (long) edge * edge,
                        fluidCount, fluidArea, forcedOrPinnedCount, forcedOrPinnedArea,
                        conservativeCount, conservativeArea,
                        mandatory.stream().sorted(java.util.Comparator.comparingLong(
                                (FallbackPlanner.SpriteCandidate c) -> c.rectangle().slotArea()).reversed())
                                .limit(12).map(c -> c.rectangle().id().toString()).toList()),
                result.failureReason().orElseThrow());
    }

    private static SpritePriority priority(
            AtlasFamily family,
            SpriteContents sprite,
            boolean missing,
            boolean configuredPin,
            boolean translucentOrFluid
    ) {
        if (missing) {
            return SpritePriority.MISSING_TEXTURE;
        }
        if (configuredPin) {
            return SpritePriority.USER_OR_API_PINNED;
        }
        if (translucentOrFluid) {
            return SpritePriority.TRANSLUCENT_OR_FLUID;
        }
        if (sprite.isAnimated()) {
            return SpritePriority.ANIMATED;
        }
        if (family.equals(AtlasFamilyRegistry.ITEMS)) {
            return SpritePriority.ITEM;
        }
        if (family.equals(AtlasFamilyRegistry.PARTICLES)) {
            return SpritePriority.PARTICLE;
        }
        return SpritePriority.OPAQUE_OR_CUTOUT_BLOCK;
    }

}
