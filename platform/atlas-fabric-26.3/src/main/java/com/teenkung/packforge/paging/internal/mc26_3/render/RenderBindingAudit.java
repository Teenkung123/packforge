package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Low-contention physical-binding contract telemetry shared with diagnostics. */
public final class RenderBindingAudit {
    private static final int MAX_SAMPLES = 32;
    private static final LongAdder MATERIALS = new LongAdder();
    private static final LongAdder PAGE_ZERO_MATERIALS = new LongAdder();
    private static final LongAdder SIDE_PAGE_MATERIALS = new LongAdder();
    private static final LongAdder MATERIAL_MISMATCHES = new LongAdder();
    private static final LongAdder CANONICAL_SIDE_PAGE_FALLBACKS = new LongAdder();
    private static final LongAdder STALE_MATERIAL_GENERATIONS = new LongAdder();
    private static final LongAdder PARTICLE_LAYERS = new LongAdder();
    private static final LongAdder PARTICLE_MISMATCHES = new LongAdder();
    private static final LongAdder SPRITE_ID_SUBMISSIONS = new LongAdder();
    private static final LongAdder SPRITE_ID_MISMATCHES = new LongAdder();
    private static final LongAdder NON_CHUNK_SUBMISSIONS = new LongAdder();
    private static final LongAdder NON_CHUNK_PAGE_SUBMISSIONS = new LongAdder();
    private static final LongAdder NON_CHUNK_QUADS = new LongAdder();
    private static final LongAdder NON_CHUNK_MISMATCHES = new LongAdder();
    private static final LongAdder ENTITY_MODEL_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_MODEL_PART_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_OVERLAY_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_ALREADY_PHYSICAL_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_RETEXTURED_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_PAGE_ZERO_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_UNMANAGED_SUBMISSIONS = new LongAdder();
    private static final LongAdder ENTITY_UNSUPPORTED_ROUTES = new LongAdder();
    private static final LongAdder ENTITY_AMBIGUOUS_TEXTURE_SLOTS = new LongAdder();
    private static final LongAdder ENTITY_TEXTURE_MISMATCHES = new LongAdder();
    private static final LongAdder BLOCK_MODEL_CENTRAL_SUBMISSIONS = new LongAdder();
    private static final LongAdder MOVING_BLOCK_SUBMISSIONS = new LongAdder();
    private static final LongAdder CRUMBLING_RETEXTURES = new LongAdder();
    private static final LongAdder OUTLINE_RETEXTURES = new LongAdder();
    private static final LongAdder EXTERNAL_STANDARD_API_SUBMISSIONS = new LongAdder();
    private static final LongAdder SPRITE_ID_PHYSICAL_RENDER_TYPES = new LongAdder();
    private static final LongAdder SPRITE_ID_PAGE_ZERO_RENDER_TYPES = new LongAdder();
    private static final LongAdder ORDINARY_ITEM_PHYSICAL_MATERIALS = new LongAdder();
    private static final LongAdder NON_CHUNK_BLOCK_PHYSICAL_GROUPS = new LongAdder();
    private static final LongAdder MOVING_BLOCK_PHYSICAL_GROUPS = new LongAdder();
    private static final LongAdder EXPLICIT_ADAPTER_RETEXTURES = new LongAdder();
    private static final LongAdder MANAGED_SIDE_PAGE_ORIGINAL_FALLBACKS = new LongAdder();
    private static final LongAdder UNMANAGED_ENTITY_PASSES = new LongAdder();
    private static final LongAdder AMBIGUOUS_DECLARED_ROUTES = new LongAdder();
    private static final LongAdder STALE_DECLARED_ROUTES = new LongAdder();
    private static final LongAdder DROPPED_VANILLA_SUBMISSIONS = new LongAdder();
    private static final ConcurrentLinkedQueue<RenderBindingViolation> SAMPLES = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<RouteEvidence> ROUTE_SAMPLES = new ConcurrentLinkedQueue<>();
    private static final Map<String, LongAdder> ROUTE_EVIDENCE = new ConcurrentHashMap<>();
    private static final AtomicInteger SAMPLE_COUNT = new AtomicInteger();
    private static final AtomicInteger ROUTE_SAMPLE_COUNT = new AtomicInteger();
    private static volatile long generation = -1L;

    private RenderBindingAudit() {}

    public static void material(SpritePhysicalBinding binding, Identifier selectedTextureId) {
        MATERIALS.increment();
        if (binding.isPageZero()) {
            PAGE_ZERO_MATERIALS.increment();
        } else {
            SIDE_PAGE_MATERIALS.increment();
            ORDINARY_ITEM_PHYSICAL_MATERIALS.increment();
        }
        if (generation >= 0 && binding.generation() >= 0 && generation != binding.generation()) {
            STALE_MATERIAL_GENERATIONS.increment();
            addSample(new RenderBindingViolation(
                    "material",
                    binding,
                    selectedTextureId,
                    "material generation does not match the active audit generation",
                    Thread.currentThread().getName()
            ));
        }
        check("material", binding, selectedTextureId, MATERIAL_MISMATCHES);
        RenderRouteTrace.record(
                RenderRouteTrace.Target.ITEM_FRAME,
                "displayed-item sprite=" + binding.spriteId()
                        + " page=" + binding.pageIndex()
                        + " physical=" + selectedTextureId
        );
    }

    public static void particleLayer(SpritePhysicalBinding binding, Identifier selectedTextureId) {
        PARTICLE_LAYERS.increment();
        check("particle-layer", binding, selectedTextureId, PARTICLE_MISMATCHES);
    }

    public static void spriteIdSubmission(SpritePhysicalBinding binding, Identifier selectedTextureId) {
        SPRITE_ID_SUBMISSIONS.increment();
        check("sprite-id", binding, selectedTextureId, SPRITE_ID_MISMATCHES);
    }

    public static void spriteIdRenderType(SpritePhysicalBinding binding) {
        if (binding.isPageZero()) {
            SPRITE_ID_PAGE_ZERO_RENDER_TYPES.increment();
        } else {
            SPRITE_ID_PHYSICAL_RENDER_TYPES.increment();
        }
        spriteIdSubmission(binding, binding.physicalTextureId());
        RenderRouteTrace.record(
                RenderRouteTrace.Target.SPRITE_ID,
                "sprite=" + binding.spriteId()
                        + " page=" + binding.pageIndex()
                        + " physical=" + binding.physicalTextureId()
        );
    }

    public static void nonChunkBlockPhysicalGroup(SpritePhysicalBinding binding) {
        NON_CHUNK_BLOCK_PHYSICAL_GROUPS.increment();
        ROUTE_EVIDENCE.computeIfAbsent(
                "block_model/physical_group",
                ignored -> new LongAdder()
        ).increment();
        String evidence = "block-model sprite=" + binding.spriteId()
                + " page=" + binding.pageIndex()
                + " physical=" + binding.physicalTextureId();
        RenderRouteTrace.record(RenderRouteTrace.Target.ITEM_FRAME, evidence);
        RenderRouteTrace.record(RenderRouteTrace.Target.BLOCK_DISPLAY, evidence);
    }

    public static void movingBlockPhysicalGroup(SpritePhysicalBinding binding) {
        MOVING_BLOCK_PHYSICAL_GROUPS.increment();
        ROUTE_EVIDENCE.computeIfAbsent(
                "moving_block/physical_group",
                ignored -> new LongAdder()
        ).increment();
    }

    public static void explicitAdapterRetexture(
            SpritePhysicalBinding binding,
            String providerId
    ) {
        EXPLICIT_ADAPTER_RETEXTURES.increment();
        ROUTE_EVIDENCE.computeIfAbsent(
                "external_declared_adapter/retextured/" + providerId,
                ignored -> new LongAdder()
        ).increment();
    }

    public static void managedSidePageOriginalFallback(
            SpritePhysicalBinding binding,
            String routeId,
            RenderType original
    ) {
        MANAGED_SIDE_PAGE_ORIGINAL_FALLBACKS.increment();
        route(
                routeId.startsWith("moving") ? RenderRoute.MOVING_BLOCK : RenderRoute.BLOCK_MODEL,
                Outcome.UNSUPPORTED,
                binding,
                original.toString(),
                PhysicalRenderTypeRetexturer.describeTextureBindings(original),
                original.toString(),
                PhysicalRenderTypeRetexturer.describeTextureBindings(original),
                routeId
        );
        check(
                routeId + "-original-fallback",
                binding,
                binding.logicalTextureId(),
                NON_CHUNK_MISMATCHES
        );
    }

    public static void unmanagedEntityPass() {
        UNMANAGED_ENTITY_PASSES.increment();
    }

    public static void ambiguousDeclaredRoute(
            @Nullable SpritePhysicalBinding binding,
            String providerId,
            String reason
    ) {
        AMBIGUOUS_DECLARED_ROUTES.increment();
        ROUTE_EVIDENCE.computeIfAbsent(
                "declared_route/ambiguous/" + providerId,
                ignored -> new LongAdder()
        ).increment();
    }

    public static void staleDeclaredRoute(
            SpritePhysicalBinding binding,
            String providerId
    ) {
        STALE_DECLARED_ROUTES.increment();
        addSample(new RenderBindingViolation(
                providerId,
                binding,
                binding.logicalTextureId(),
                "declared route binding is stale or internally inconsistent",
                Thread.currentThread().getName()
        ));
    }

    public static void nonChunkSubmission(int physicalPageCount) {
        if (physicalPageCount <= 0) {
            throw new IllegalArgumentException("physicalPageCount must be positive");
        }
        NON_CHUNK_SUBMISSIONS.increment();
        NON_CHUNK_PAGE_SUBMISSIONS.add(physicalPageCount);
    }

    public static void nonChunkBlock(SpritePhysicalBinding binding, Identifier selectedTextureId) {
        NON_CHUNK_QUADS.increment();
        check("non-chunk-block", binding, selectedTextureId, NON_CHUNK_MISMATCHES);
    }

    public static void blockModelCentralSubmission() {
        BLOCK_MODEL_CENTRAL_SUBMISSIONS.increment();
    }

    /**
     * Records one decision at the concrete model, model-part, block-model, moving-block, or overlay boundary.
     * Strings are deliberately supplied by the caller: this audit must not inspect renderer internals in a hot path.
     */
    public static Outcome route(
            RenderRoute route,
            Outcome outcome,
            @Nullable SpritePhysicalBinding binding,
            String originalRenderType,
            String originalTextureBindings,
            String selectedRenderType,
            String selectedTextureBindings,
            @Nullable String providerId
    ) {
        java.util.Objects.requireNonNull(route, "route");
        java.util.Objects.requireNonNull(outcome, "outcome");
        java.util.Objects.requireNonNull(originalRenderType, "originalRenderType");
        java.util.Objects.requireNonNull(originalTextureBindings, "originalTextureBindings");
        java.util.Objects.requireNonNull(selectedRenderType, "selectedRenderType");
        java.util.Objects.requireNonNull(selectedTextureBindings, "selectedTextureBindings");

        switch (route) {
            case MODEL, SPECIAL_MODEL -> ENTITY_MODEL_SUBMISSIONS.increment();
            case MODEL_PART -> ENTITY_MODEL_PART_SUBMISSIONS.increment();
            case ENTITY_OVERLAY -> ENTITY_OVERLAY_SUBMISSIONS.increment();
            case BLOCK_MODEL -> { }
            case MOVING_BLOCK -> MOVING_BLOCK_SUBMISSIONS.increment();
            case EXTERNAL_STANDARD_API, EXTERNAL_DECLARED_ADAPTER ->
                    EXTERNAL_STANDARD_API_SUBMISSIONS.increment();
            case SPRITE_ID_STANDARD -> { }
            case CRUMBLING -> { }
        }
        if (isEntityRoute(route)) {
            switch (outcome) {
                case ALREADY_PHYSICAL -> ENTITY_ALREADY_PHYSICAL_SUBMISSIONS.increment();
                case RETEXTURED -> ENTITY_RETEXTURED_SUBMISSIONS.increment();
                case PAGE_ZERO -> ENTITY_PAGE_ZERO_SUBMISSIONS.increment();
                case UNMANAGED -> ENTITY_UNMANAGED_SUBMISSIONS.increment();
                case UNSUPPORTED -> ENTITY_UNSUPPORTED_ROUTES.increment();
                case AMBIGUOUS -> ENTITY_AMBIGUOUS_TEXTURE_SLOTS.increment();
                case MISMATCH -> ENTITY_TEXTURE_MISMATCHES.increment();
            }
        }
        if (route == RenderRoute.CRUMBLING && outcome == Outcome.RETEXTURED) {
            CRUMBLING_RETEXTURES.increment();
        }
        String key = route.name().toLowerCase(java.util.Locale.ROOT) + "/"
                + outcome.name().toLowerCase(java.util.Locale.ROOT);
        ROUTE_EVIDENCE.computeIfAbsent(key, ignored -> new LongAdder()).increment();
        if (shouldSample(outcome, binding)) {
            addRouteSample(new RouteEvidence(
                    route, outcome, binding == null ? null : binding.spriteId(),
                    binding == null ? null : binding.family().id().toString(), binding == null ? -1L : binding.generation(),
                    binding == null ? -1 : binding.pageIndex(), binding == null ? null : binding.logicalTextureId(),
                    binding == null ? null : binding.physicalTextureId(), originalRenderType, originalTextureBindings,
                    selectedRenderType, selectedTextureBindings, Thread.currentThread().getName(), providerId
            ));
        }
        return outcome;
    }

    /** Records retouched auxiliary state while keeping the route result evidence in {@link #route}. */
    public static void retexturedPass(boolean crumbling, boolean outline) {
        if (crumbling) CRUMBLING_RETEXTURES.increment();
        if (outline) OUTLINE_RETEXTURES.increment();
    }

    private static boolean isEntityRoute(RenderRoute route) {
        return route == RenderRoute.MODEL || route == RenderRoute.MODEL_PART
                || route == RenderRoute.ENTITY_OVERLAY || route == RenderRoute.SPECIAL_MODEL
                || route == RenderRoute.CRUMBLING;
    }

    private static boolean shouldSample(Outcome outcome, @Nullable SpritePhysicalBinding binding) {
        return outcome == Outcome.MISMATCH || outcome == Outcome.UNSUPPORTED || outcome == Outcome.AMBIGUOUS
                || (binding != null && !binding.isPageZero()
                && (outcome == Outcome.RETEXTURED || outcome == Outcome.ALREADY_PHYSICAL));
    }

    private static void check(String route, SpritePhysicalBinding binding, Identifier selectedTextureId, LongAdder mismatchCounter) {
        ROUTE_EVIDENCE.computeIfAbsent(
                binding.family().id() + "/page-" + binding.pageIndex() + "/" + route,
                ignored -> new LongAdder()
        ).increment();
        if (binding.isPageZero() || binding.physicalTextureId().equals(selectedTextureId)) return;
        mismatchCounter.increment();
        if (selectedTextureId.equals(binding.logicalTextureId())) CANONICAL_SIDE_PAGE_FALLBACKS.increment();
        addSample(new RenderBindingViolation(route, binding, selectedTextureId,
                "side-page UVs would be sampled from a different texture", Thread.currentThread().getName()));
    }

    private static void addSample(RenderBindingViolation violation) {
        if (SAMPLE_COUNT.getAndIncrement() < MAX_SAMPLES) SAMPLES.add(violation);
    }

    private static void addRouteSample(RouteEvidence evidence) {
        if (ROUTE_SAMPLE_COUNT.getAndIncrement() < MAX_SAMPLES) ROUTE_SAMPLES.add(evidence);
    }

    public static Snapshot snapshot() {
        Map<String, Long> evidence = ROUTE_EVIDENCE.entrySet().stream().collect(
                java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().sum())
        );
        return new Snapshot(generation, MATERIALS.sum(), PAGE_ZERO_MATERIALS.sum(), SIDE_PAGE_MATERIALS.sum(),
                MATERIAL_MISMATCHES.sum(), CANONICAL_SIDE_PAGE_FALLBACKS.sum(), STALE_MATERIAL_GENERATIONS.sum(),
                PARTICLE_LAYERS.sum(), PARTICLE_MISMATCHES.sum(), SPRITE_ID_SUBMISSIONS.sum(),
                SPRITE_ID_MISMATCHES.sum(), NON_CHUNK_SUBMISSIONS.sum(), NON_CHUNK_PAGE_SUBMISSIONS.sum(),
                NON_CHUNK_QUADS.sum(), NON_CHUNK_MISMATCHES.sum(),
                evidence, List.copyOf(new ArrayList<>(SAMPLES)),
                ENTITY_MODEL_SUBMISSIONS.sum(), ENTITY_MODEL_PART_SUBMISSIONS.sum(), ENTITY_OVERLAY_SUBMISSIONS.sum(),
                ENTITY_ALREADY_PHYSICAL_SUBMISSIONS.sum(), ENTITY_RETEXTURED_SUBMISSIONS.sum(),
                ENTITY_PAGE_ZERO_SUBMISSIONS.sum(), ENTITY_UNMANAGED_SUBMISSIONS.sum(), ENTITY_UNSUPPORTED_ROUTES.sum(),
                ENTITY_AMBIGUOUS_TEXTURE_SLOTS.sum(), ENTITY_TEXTURE_MISMATCHES.sum(),
                BLOCK_MODEL_CENTRAL_SUBMISSIONS.sum(), MOVING_BLOCK_SUBMISSIONS.sum(), CRUMBLING_RETEXTURES.sum(),
                OUTLINE_RETEXTURES.sum(), EXTERNAL_STANDARD_API_SUBMISSIONS.sum(),
                List.copyOf(new ArrayList<>(ROUTE_SAMPLES)),
                SPRITE_ID_PHYSICAL_RENDER_TYPES.sum(), SPRITE_ID_PAGE_ZERO_RENDER_TYPES.sum(),
                ORDINARY_ITEM_PHYSICAL_MATERIALS.sum(), NON_CHUNK_BLOCK_PHYSICAL_GROUPS.sum(),
                MOVING_BLOCK_PHYSICAL_GROUPS.sum(), EXPLICIT_ADAPTER_RETEXTURES.sum(),
                MANAGED_SIDE_PAGE_ORIGINAL_FALLBACKS.sum(), UNMANAGED_ENTITY_PASSES.sum(),
                AMBIGUOUS_DECLARED_ROUTES.sum(), STALE_DECLARED_ROUTES.sum(),
                DROPPED_VANILLA_SUBMISSIONS.sum());
    }

    /** Clears bounded evidence at a generation boundary; callers own lifecycle timing. */
    public static void clear() {
        MATERIALS.reset(); PAGE_ZERO_MATERIALS.reset(); SIDE_PAGE_MATERIALS.reset();
        MATERIAL_MISMATCHES.reset(); CANONICAL_SIDE_PAGE_FALLBACKS.reset();
        STALE_MATERIAL_GENERATIONS.reset();
        PARTICLE_LAYERS.reset(); PARTICLE_MISMATCHES.reset(); SPRITE_ID_SUBMISSIONS.reset();
        SPRITE_ID_MISMATCHES.reset(); NON_CHUNK_SUBMISSIONS.reset(); NON_CHUNK_PAGE_SUBMISSIONS.reset();
        NON_CHUNK_QUADS.reset(); NON_CHUNK_MISMATCHES.reset();
        ENTITY_MODEL_SUBMISSIONS.reset(); ENTITY_MODEL_PART_SUBMISSIONS.reset(); ENTITY_OVERLAY_SUBMISSIONS.reset();
        ENTITY_ALREADY_PHYSICAL_SUBMISSIONS.reset(); ENTITY_RETEXTURED_SUBMISSIONS.reset();
        ENTITY_PAGE_ZERO_SUBMISSIONS.reset(); ENTITY_UNMANAGED_SUBMISSIONS.reset(); ENTITY_UNSUPPORTED_ROUTES.reset();
        ENTITY_AMBIGUOUS_TEXTURE_SLOTS.reset(); ENTITY_TEXTURE_MISMATCHES.reset();
        BLOCK_MODEL_CENTRAL_SUBMISSIONS.reset(); MOVING_BLOCK_SUBMISSIONS.reset(); CRUMBLING_RETEXTURES.reset();
        OUTLINE_RETEXTURES.reset(); EXTERNAL_STANDARD_API_SUBMISSIONS.reset();
        SPRITE_ID_PHYSICAL_RENDER_TYPES.reset(); SPRITE_ID_PAGE_ZERO_RENDER_TYPES.reset();
        ORDINARY_ITEM_PHYSICAL_MATERIALS.reset(); NON_CHUNK_BLOCK_PHYSICAL_GROUPS.reset();
        MOVING_BLOCK_PHYSICAL_GROUPS.reset(); EXPLICIT_ADAPTER_RETEXTURES.reset();
        MANAGED_SIDE_PAGE_ORIGINAL_FALLBACKS.reset(); UNMANAGED_ENTITY_PASSES.reset();
        AMBIGUOUS_DECLARED_ROUTES.reset(); STALE_DECLARED_ROUTES.reset();
        DROPPED_VANILLA_SUBMISSIONS.reset();
        ROUTE_EVIDENCE.clear(); SAMPLES.clear(); ROUTE_SAMPLES.clear(); SAMPLE_COUNT.set(0); ROUTE_SAMPLE_COUNT.set(0);
    }

    /** Starts a new immutable diagnostic window for a published atlas generation. */
    public static synchronized void clearForGeneration(long newGeneration) {
        if (newGeneration < 0) throw new IllegalArgumentException("generation must not be negative");
        clear();
        generation = newGeneration;
    }

    public record Snapshot(long generation, long materials, long pageZeroMaterials, long sidePageMaterials,
                           long materialTextureMismatchCount, long canonicalFallbackForSidePageCount,
                           long staleMaterialGenerationCount,
                           long particleLayers, long particleLayerTextureMismatchCount, long spriteIdSubmissions,
                           long spriteIdLogicalMismatchCount, long nonChunkSubmissions,
                           long nonChunkPageSubmissions, long nonChunkQuads,
                           long nonChunkTextureMismatchCount, Map<String, Long> routeEvidence,
                           List<RenderBindingViolation> violations,
                           long entityModelSubmissions, long entityModelPartSubmissions, long entityOverlaySubmissions,
                           long entityAlreadyPhysicalSubmissions, long entityRetexturedSubmissions,
                           long entityPageZeroSubmissions, long entityUnmanagedSubmissions,
                           long entityUnsupportedRouteCount, long entityAmbiguousTextureSlotCount,
                           long entityTextureMismatchCount, long blockModelCentralSubmissions,
                           long movingBlockSubmissions, long crumblingRetextures, long outlineRetextures,
                           long externalStandardApiSubmissions, List<RouteEvidence> routeSamples,
                           long spriteIdPhysicalRenderType, long spriteIdPageZeroRenderType,
                           long ordinaryItemPhysicalMaterial, long nonChunkBlockPhysicalGroup,
                           long movingBlockPhysicalGroup, long explicitAdapterRetexture,
                           long managedSidePageOriginalFallback, long unmanagedEntityPass,
                           long ambiguousDeclaredRoute, long staleDeclaredRoute,
                           long droppedVanillaSubmissions) {}

    public enum Outcome {
        UNMANAGED,
        PAGE_ZERO,
        ALREADY_PHYSICAL,
        RETEXTURED,
        UNSUPPORTED,
        AMBIGUOUS,
        MISMATCH
    }

    /** Bounded contextual evidence for failed and successful side-page render-route decisions. */
    public record RouteEvidence(
            RenderRoute route, Outcome outcome, @Nullable Identifier spriteId, @Nullable String familyId,
            long generation, int pageIndex, @Nullable Identifier logicalTextureId, @Nullable Identifier expectedPhysicalTextureId,
            String originalRenderType, String originalTextureBindings, String selectedRenderType,
            String selectedTextureBindings, String threadName, @Nullable String providerId
    ) {}
}
