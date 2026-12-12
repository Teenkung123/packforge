package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasSpriteIdentity;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.SpritePhysicalBinding;
import com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render.RenderSetupAccessor;
import com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render.RenderSetupTextureBindingAccessor;
import com.teenkung.packforge.paging.internal.mc26_3.mixin.common.render.RenderTypeAccessor;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Clones a RenderType while replacing exactly one managed atlas texture slot.
 * Every non-texture setup property and every unrelated texture binding is
 * retained byte-for-byte through the target class accessors.
 */
public final class PhysicalRenderTypeRetexturer {

    private static final Map<CacheKey, RenderType> CACHE = new ConcurrentHashMap<>();

    private PhysicalRenderTypeRetexturer() {
    }

    public static Selection select(RenderRoute route, RenderType original, TextureAtlasSprite sprite) {
        return select(route, original, sprite, null);
    }

    public static Selection select(
            RenderRoute route,
            RenderType original,
            TextureAtlasSprite sprite,
            @Nullable String declaredTextureSlot
    ) {
        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(sprite, "sprite");

        SpritePhysicalBinding binding = AtlasSpriteIdentity.binding(sprite).orElse(null);
        if (binding == null) {
            return new Selection(
                    original,
                    sprite.atlasLocation(),
                    Outcome.UNMANAGED,
                    "sprite is not owned by a managed atlas family",
                    null
            );
        }
        return selectDeclaredFamilyTexture(
                route,
                original,
                binding,
                binding.logicalTextureId(),
                declaredTextureSlot
        );
    }

    public static Selection selectDeclaredFamilyTexture(
            RenderRoute route,
            RenderType original,
            SpritePhysicalBinding binding,
            Identifier expectedLogicalAtlas
    ) {
        return selectDeclaredFamilyTexture(route, original, binding, expectedLogicalAtlas, null);
    }

    public static Selection selectDeclaredFamilyTexture(
            RenderRoute route,
            RenderType original,
            SpritePhysicalBinding binding,
            Identifier expectedLogicalAtlas,
            @Nullable String declaredTextureSlot
    ) {
        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(expectedLogicalAtlas, "expectedLogicalAtlas");

        if (!route.ownsPhysicalTextureSubstitution()) {
            return unsupported(
                    original,
                    binding,
                    Outcome.UNSUPPORTED_ROUTE,
                    "route does not own physical texture substitution: " + route
            );
        }
        if (route == RenderRoute.EXTERNAL_DECLARED_ADAPTER && declaredTextureSlot == null) {
            return unsupported(
                    original,
                    binding,
                    Outcome.UNSUPPORTED_ROUTE,
                    "external adapters must declare an exact texture slot"
            );
        }
        if (!binding.logicalTextureId().equals(expectedLogicalAtlas)) {
            return unsupported(
                    original,
                    binding,
                    Outcome.UNSUPPORTED_ROUTE,
                    "binding logical atlas " + binding.logicalTextureId()
                            + " does not match declared atlas " + expectedLogicalAtlas
            );
        }

        long activeGeneration = AtlasPageRegistry.instance().generation();
        if (!isCurrentGeneration(binding, activeGeneration)) {
            return unsupported(
                    original,
                    binding,
                    Outcome.STALE_GENERATION,
                    "sprite generation " + binding.generation()
                            + " does not match active generation " + activeGeneration
            );
        }

        SetupSnapshot setup = SetupSnapshot.capture(
                ((RenderSetupAccessor) (Object)
                        ((RenderTypeAccessor) (Object) original).resourcepackunbounded$getState())
        );
        SlotSelection slots = locateSlot(setup, binding, declaredTextureSlot);
        if (slots.outcome() == Outcome.ALREADY_PHYSICAL || slots.outcome() == Outcome.PAGE_ZERO) {
            return new Selection(
                    original,
                    binding.physicalTextureId(),
                    slots.outcome(),
                    slots.reason(),
                    slots.slot()
            );
        }
        if (slots.outcome() == Outcome.AMBIGUOUS_TEXTURE_SLOT
                || slots.outcome() == Outcome.UNSUPPORTED_ROUTE) {
            return unsupported(original, binding, slots.outcome(), slots.reason());
        }

        String slot = Objects.requireNonNull(slots.slot(), "replaceable slot");
        CacheKey key = new CacheKey(
                binding.generation(),
                original,
                binding.physicalTextureId(),
                slot
        );
        RenderType selected = CACHE.computeIfAbsent(key, ignored -> {
            SetupSnapshot physicalSetup = setup.withTexture(slot, binding.physicalTextureId());
            String name = diagnosticName(original, binding);
            return RenderTypeAccessor.resourcepackunbounded$create(name, physicalSetup.create());
        });
        return new Selection(
                selected,
                binding.physicalTextureId(),
                Outcome.RETEXTURED,
                "replaced managed atlas texture slot " + slot,
                slot
        );
    }

    static boolean isCurrentGeneration(
            SpritePhysicalBinding binding,
            long activeGeneration
    ) {
        return binding.isPageZero()
                || (binding.generation() >= 0
                && activeGeneration >= 0
                && binding.generation() == activeGeneration);
    }

    public static void clear() {
        CACHE.clear();
    }

    public static int cacheSize() {
        return CACHE.size();
    }

    public static Map<Long, Long> cacheEntriesByGeneration() {
        Map<Long, Long> counts = new LinkedHashMap<>();
        CACHE.keySet().forEach(key -> counts.merge(key.generation, 1L, Long::sum));
        return Map.copyOf(counts);
    }

    public static String describeTextureBindings(RenderType renderType) {
        try {
            RenderSetup state =
                    ((RenderTypeAccessor) (Object) renderType).resourcepackunbounded$getState();
            return SetupSnapshot.capture((RenderSetupAccessor) (Object) state).textureSummary();
        } catch (RuntimeException failure) {
            return "<unavailable:" + failure.getClass().getSimpleName() + ">";
        }
    }

    private static Selection unsupported(
            RenderType original,
            SpritePhysicalBinding binding,
            Outcome outcome,
            String reason
    ) {
        return new Selection(original, binding.physicalTextureId(), outcome, reason, null);
    }

    static SlotSelection locateSlot(
            SetupSnapshot setup,
            SpritePhysicalBinding binding,
            @Nullable String declaredTextureSlot
    ) {
        if (declaredTextureSlot != null) {
            TextureBindingSnapshot declared = setup.textures().get(declaredTextureSlot);
            if (declared == null) {
                return new SlotSelection(
                        Outcome.UNSUPPORTED_ROUTE,
                        null,
                        "declared texture slot does not exist: " + declaredTextureSlot
                );
            }
            if (declared.location().equals(binding.physicalTextureId())) {
                return new SlotSelection(
                        binding.isPageZero() ? Outcome.PAGE_ZERO : Outcome.ALREADY_PHYSICAL,
                        declaredTextureSlot,
                        "declared slot already binds the expected physical texture"
                );
            }
            if (!declared.location().equals(binding.logicalTextureId())) {
                return new SlotSelection(
                        Outcome.UNSUPPORTED_ROUTE,
                        null,
                        "declared slot does not bind the managed logical atlas: " + declaredTextureSlot
                );
            }
            return binding.isPageZero()
                    ? new SlotSelection(
                            Outcome.PAGE_ZERO,
                            declaredTextureSlot,
                            "declared slot binds canonical page zero"
                    )
                    : new SlotSelection(
                            Outcome.RETEXTURED,
                            declaredTextureSlot,
                            "declared slot safely identifies the managed atlas sampler"
                    );
        }

        String canonicalSlot = null;
        String physicalSlot = null;
        int canonicalMatches = 0;
        int physicalMatches = 0;
        for (Map.Entry<String, TextureBindingSnapshot> entry : setup.textures().entrySet()) {
            Identifier location = entry.getValue().location();
            if (location.equals(binding.logicalTextureId())) {
                canonicalMatches++;
                canonicalSlot = entry.getKey();
            }
            if (location.equals(binding.physicalTextureId())) {
                physicalMatches++;
                physicalSlot = entry.getKey();
            }
        }

        if (binding.isPageZero()) {
            if (canonicalMatches == 1) {
                return new SlotSelection(Outcome.PAGE_ZERO, canonicalSlot, "canonical page-zero slot is intact");
            }
            if (canonicalMatches > 1) {
                return new SlotSelection(
                        Outcome.AMBIGUOUS_TEXTURE_SLOT,
                        null,
                        "multiple texture slots bind the canonical managed atlas"
                );
            }
            return new SlotSelection(
                    Outcome.UNSUPPORTED_ROUTE,
                    null,
                    "render type has no canonical managed atlas texture slot"
            );
        }

        if (physicalMatches == 1 && canonicalMatches == 0) {
            return new SlotSelection(
                    Outcome.ALREADY_PHYSICAL,
                    physicalSlot,
                    "render type already binds the expected physical atlas page"
            );
        }
        if (physicalMatches > 1 || (physicalMatches > 0 && canonicalMatches > 0)) {
            return new SlotSelection(
                    Outcome.AMBIGUOUS_TEXTURE_SLOT,
                    null,
                    "render type has ambiguous logical/physical managed atlas bindings"
            );
        }
        if (canonicalMatches == 1) {
            return new SlotSelection(
                    Outcome.RETEXTURED,
                    canonicalSlot,
                    "one canonical managed atlas slot can be replaced safely"
            );
        }
        if (canonicalMatches > 1) {
            return new SlotSelection(
                    Outcome.AMBIGUOUS_TEXTURE_SLOT,
                    null,
                    "multiple texture slots bind the canonical managed atlas"
            );
        }
        return new SlotSelection(
                Outcome.UNSUPPORTED_ROUTE,
                null,
                "render type has no safe managed atlas texture slot"
        );
    }

    private static String diagnosticName(RenderType original, SpritePhysicalBinding binding) {
        String semantic = original.toString().replaceAll("[^A-Za-z0-9_]+", "_");
        if (semantic.length() > 48) {
            semantic = semantic.substring(0, 48);
        }
        return "resourcepackunbounded_" + semantic
                + "_g" + binding.generation()
                + "_p" + binding.pageIndex();
    }

    public enum Outcome {
        UNMANAGED(true),
        PAGE_ZERO(true),
        ALREADY_PHYSICAL(true),
        RETEXTURED(true),
        UNSUPPORTED_ROUTE(false),
        AMBIGUOUS_TEXTURE_SLOT(false),
        STALE_GENERATION(false);

        private final boolean supported;

        Outcome(boolean supported) {
            this.supported = supported;
        }

        public boolean supported() {
            return supported;
        }
    }

    public record Selection(
            RenderType renderType,
            Identifier selectedTexture,
            Outcome outcome,
            String reason,
            @Nullable String textureSlot
    ) {
        public Selection {
            Objects.requireNonNull(renderType, "renderType");
            Objects.requireNonNull(selectedTexture, "selectedTexture");
            Objects.requireNonNull(outcome, "outcome");
            Objects.requireNonNull(reason, "reason");
        }

        public boolean canRetexture() {
            return outcome.supported();
        }
    }

    record SetupSnapshot(
            RenderPipeline pipeline,
            @Nullable OitPipelineSet oitPipelineSet,
            Map<String, TextureBindingSnapshot> textures,
            TextureTransform textureTransform,
            RenderSetup.OutlineProperty outlineProperty,
            @Nullable String outlineTextureName,
            boolean useLightmap,
            boolean useOverlay,
            boolean affectsCrumbling,
            boolean sortOnUpload,
            LayeringTransform layeringTransform,
            boolean forceSolidModelPhase
    ) {
        SetupSnapshot {
            textures = Collections.unmodifiableMap(new LinkedHashMap<>(textures));
        }

        static SetupSnapshot capture(RenderSetupAccessor setup) {
            Map<String, TextureBindingSnapshot> textures = new LinkedHashMap<>();
            setup.resourcepackunbounded$getTextures().forEach((slot, rawBinding) -> {
                RenderSetupTextureBindingAccessor binding =
                        (RenderSetupTextureBindingAccessor) rawBinding;
                textures.put(slot, new TextureBindingSnapshot(
                        binding.resourcepackunbounded$getLocation(),
                        binding.resourcepackunbounded$getSampler()
                ));
            });
            return new SetupSnapshot(
                    setup.resourcepackunbounded$getPipeline(),
                    setup.resourcepackunbounded$getOitPipelineSet(),
                    textures,
                    setup.resourcepackunbounded$getTextureTransform(),
                    setup.resourcepackunbounded$getOutlineProperty(),
                    setup.resourcepackunbounded$getOutlineTextureName(),
                    setup.resourcepackunbounded$usesLightmap(),
                    setup.resourcepackunbounded$usesOverlay(),
                    setup.resourcepackunbounded$affectsCrumbling(),
                    setup.resourcepackunbounded$sortsOnUpload(),
                    setup.resourcepackunbounded$getLayeringTransform(),
                    setup.resourcepackunbounded$forcesSolidModelPhase()
            );
        }

        SetupSnapshot withTexture(String slot, Identifier location) {
            Map<String, TextureBindingSnapshot> replacement = new LinkedHashMap<>(textures);
            TextureBindingSnapshot current = Objects.requireNonNull(
                    replacement.get(slot),
                    "missing texture slot " + slot
            );
            replacement.put(slot, new TextureBindingSnapshot(location, current.sampler()));
            return new SetupSnapshot(
                    pipeline,
                    oitPipelineSet,
                    replacement,
                    textureTransform,
                    outlineProperty,
                    outlineTextureName,
                    useLightmap,
                    useOverlay,
                    affectsCrumbling,
                    sortOnUpload,
                    layeringTransform,
                    forceSolidModelPhase
            );
        }

        RenderSetup create() {
            RenderSetup.RenderSetupBuilder builder = RenderSetup.builder(pipeline);
            textures.forEach((slot, binding) ->
                    builder.withTexture(slot, binding.location(), binding.sampler()));
            if (useLightmap) builder.useLightmap();
            if (useOverlay) builder.useOverlay();
            if (affectsCrumbling) builder.affectsCrumbling();
            if (sortOnUpload) builder.sortOnUpload();
            builder.setLayeringTransform(layeringTransform);
            builder.setTextureTransform(textureTransform);
            builder.setOutline(outlineProperty, outlineTextureName);
            builder.setOitPipelines(oitPipelineSet);
            if (forceSolidModelPhase) builder.withForcedSolidModelPhase();
            return builder.createRenderSetup();
        }

        String textureSummary() {
            return textures.entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + entry.getValue().location())
                    .sorted()
                    .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        }
    }

    record TextureBindingSnapshot(Identifier location, Supplier<GpuSampler> sampler) {
        TextureBindingSnapshot {
            Objects.requireNonNull(location, "location");
            Objects.requireNonNull(sampler, "sampler");
        }
    }

    record SlotSelection(Outcome outcome, @Nullable String slot, String reason) {
    }

    private static final class CacheKey {
        private final long generation;
        private final RenderType original;
        private final Identifier physicalTexture;
        private final String textureSlot;
        private final int hash;

        private CacheKey(
                long generation,
                RenderType original,
                Identifier physicalTexture,
                String textureSlot
        ) {
            this.generation = generation;
            this.original = original;
            this.physicalTexture = physicalTexture;
            this.textureSlot = textureSlot;
            this.hash = Objects.hash(
                    generation,
                    System.identityHashCode(original),
                    physicalTexture,
                    textureSlot
            );
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof CacheKey key
                    && generation == key.generation
                    && original == key.original
                    && physicalTexture.equals(key.physicalTexture)
                    && textureSlot.equals(key.textureSlot);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }
}
