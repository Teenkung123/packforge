package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import com.teenkung.packforge.paging.internal.api.ResourcePackUnboundedApi;
import com.teenkung.packforge.paging.internal.core.policy.MemoryEstimator;
import com.teenkung.packforge.paging.internal.mc26_3.config.EffectiveResourcePackUnboundedConfig;
import com.mojang.logging.LogUtils;
import com.teenkung.packforge.paging.internal.mc26_3.fabric.PackForgePagingGate;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public final class ResourcePackUnboundedReloadCoordinator {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourcePackUnboundedReloadCoordinator INSTANCE =
            new ResourcePackUnboundedReloadCoordinator();

    private final AtomicLong generations = new AtomicLong();
    private final Map<ResourceManager, ResourcePackUnboundedReloadContext> contexts =
            Collections.synchronizedMap(new IdentityHashMap<>());
    private final PagedAtlasLoader loader = new PagedAtlasLoader();
    private final PagedAtlasPlanner planner = new PagedAtlasPlanner();
    private final MemoryEstimator memoryEstimator = new MemoryEstimator();
    private final SingleApplyGate singleApplyGate = new SingleApplyGate();

    private volatile EffectiveResourcePackUnboundedConfig config;
    private volatile boolean terrainPagingAvailable;
    private volatile Consumer<ResourcePackUnboundedReloadContext> successfulReloadListener = ignored -> {
    };
    private volatile Consumer<ResourcePackUnboundedReloadContext> attemptCompletedListener = ignored -> {
    };
    private volatile Consumer<ResourcePackUnboundedReloadContext> attemptCreatedListener = ignored -> {
    };
    private volatile Consumer<ResourcePackUnboundedReloadContext> backendStateListener = ignored -> {
    };
    private volatile AtlasBackendLifecycle backendLifecycle = AtlasBackendLifecycle.IMMEDIATE;
    private final AtomicReference<ResourcePackUnboundedReloadContext> latestCompletedAttempt =
            new AtomicReference<>();

    private ResourcePackUnboundedReloadCoordinator() {
    }

    public static ResourcePackUnboundedReloadCoordinator instance() {
        return INSTANCE;
    }

    /**
     * Loader bootstrap call. Invoke once after config/backend selection and before
     * the first client resource reload.
     */
    public static ResourcePackUnboundedServiceImpl bootstrap(
            EffectiveResourcePackUnboundedConfig config,
            boolean terrainPagingAvailable
    ) {
        INSTANCE.configure(config, terrainPagingAvailable);
        ResourcePackUnboundedServiceImpl service = ResourcePackUnboundedServiceImpl.instance();
        ResourcePackUnboundedApi.install(service);
        return service;
    }

    public synchronized void configure(
            EffectiveResourcePackUnboundedConfig config,
            boolean terrainPagingAvailable
    ) {
        this.config = java.util.Objects.requireNonNull(config, "config");
        this.terrainPagingAvailable = terrainPagingAvailable;
    }

    public boolean configured() {
        return config != null;
    }

    public Optional<com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasAttemptProgressSnapshot> activeAttemptSnapshot() {
        return activeAttemptSnapshots().stream().findFirst();
    }

    public List<com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasAttemptProgressSnapshot> activeAttemptSnapshots() {
        synchronized (contexts) {
            return contexts.values().stream()
                    .map(ResourcePackUnboundedReloadContext::progressSnapshot)
                    .sorted(java.util.Comparator.comparingLong(
                            com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasAttemptProgressSnapshot::attemptId))
                    .toList();
        }
    }

    public Optional<ResourcePackUnboundedReloadContext> activeAttempt(long attemptId) {
        synchronized (contexts) {
            return contexts.values().stream().filter(context -> context.attemptId() == attemptId).findFirst();
        }
    }

    public void setSuccessfulReloadListener(Consumer<ResourcePackUnboundedReloadContext> listener) {
        successfulReloadListener = java.util.Objects.requireNonNull(listener, "listener");
    }

    /** Receives successful, noop and failed attempts after their terminal state is known. */
    public void setAttemptCompletedListener(Consumer<ResourcePackUnboundedReloadContext> listener) {
        attemptCompletedListener = java.util.Objects.requireNonNull(listener, "listener");
    }

    public void setAttemptCreatedListener(Consumer<ResourcePackUnboundedReloadContext> listener) {
        attemptCreatedListener = java.util.Objects.requireNonNull(listener, "listener");
    }

    public void setBackendStateListener(Consumer<ResourcePackUnboundedReloadContext> listener) {
        backendStateListener = java.util.Objects.requireNonNull(listener, "listener");
    }

    public void setBackendLifecycle(AtlasBackendLifecycle lifecycle) {
        backendLifecycle = java.util.Objects.requireNonNull(lifecycle, "lifecycle");
    }

    public void backendActivationAcknowledged(long generation) {
        ResourcePackUnboundedReloadContext context = attemptForGeneration(generation);
        if (context == null) {
            return;
        }
        context.backendActivationAcknowledged();
        if (latestCompletedAttempt.get() == context) {
            backendStateListener.accept(context);
        }
    }

    public void backendActivationFailed(long generation, Throwable failure) {
        ResourcePackUnboundedReloadContext context = attemptForGeneration(generation);
        if (context == null) {
            return;
        }
        context.backendActivationFailed(failure);
        if (latestCompletedAttempt.get() == context) {
            backendStateListener.accept(context);
        }
    }

    public synchronized void prepareSharedState(PreparableReloadListener.SharedState state) {
        // Minecraft can fall back to another device even with an explicit preference.
        if (config != null) {
            String backend = RenderSystem.getDevice().getDeviceInfo().backendName();
            if (!PackForgePagingGate.matchesDevice(backend)) {
                com.teenkung.packforge.client.config.AtlasPagingAvailability.register(false, false);
                config = null;
                LOGGER.warn("Internal paging unavailable: active backend {} differs from the saved preference", backend);
            }
        }
        EffectiveResourcePackUnboundedConfig currentConfig = config;
        if (currentConfig == null) {
            return;
        }
        String selectedPacks = String.join(
                "\u001f",
                Minecraft.getInstance().getResourcePackRepository().getSelectedIds()
        );
        String packFingerprint = java.util.UUID.nameUUIDFromBytes(
                selectedPacks.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        ).toString();
        ResourceManager resources = state.resourceManager();
        ExternalReloadIdentity reloadIdentity = singleApplyGate.acquire(resources, packFingerprint);
        synchronized (contexts) {
            ResourcePackUnboundedReloadContext existing = contexts.get(resources);
            if (existing != null) {
                state.set(ResourcePackUnboundedReloadContext.STATE_KEY, existing);
                return;
            }
        }
        LateTranslucentViolationTracker.beginExternalReload(packFingerprint);
        AtlasIntegrationSnapshot integrations =
                ResourcePackUnboundedServiceImpl.instance().snapshotRegistrations();
        TerrainSemanticUsageAttempt semanticUsageAttempt =
                TerrainSemanticUsageCoordinator.instance().begin(
                        reloadIdentity,
                        integrations.terrainSemanticAdvisors()
                );
        long configuredMemory = currentConfig.pages().memoryBudget().explicitBytes().orElse(0L);
        DebugLimitSnapshot limits = DebugLimitSnapshot.capture(
                RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize(), configuredMemory);
        boolean bypassPaging = Boolean.getBoolean("resourcepackunbounded.debug.bypassPaging");
        ResourcePackUnboundedReloadContext context = new ResourcePackUnboundedReloadContext(
                generations.incrementAndGet(),
                resources,
                currentConfig,
                bypassPaging ? Set.of() : enabledFamilies(currentConfig),
                terrainPagingAvailable,
                effectivePagingCapabilities(terrainPagingAvailable),
                planner,
                limits,
                reloadIdentity,
                integrations,
                semanticUsageAttempt
        );
        com.teenkung.packforge.paging.internal.mc26_3.render
                .AtlasRenderRouteAdapterRegistry26_3.activateSnapshot(context.generation());
        com.teenkung.packforge.paging.internal.mc26_3.render.RenderBindingAudit.clearForGeneration(
                context.generation()
        );
        com.teenkung.packforge.paging.internal.mc26_3.fallback.ScaleAlphaAudit.clearForGeneration(
                context.generation()
        );
        if (bypassPaging) {
            context.markPagingBypassed();
        }
        contexts.put(resources, context);
        state.set(ResourcePackUnboundedReloadContext.STATE_KEY, context);
        attemptCreatedListener.accept(context);
    }

    private com.teenkung.packforge.paging.internal.mc26_3.render.AtlasPagingCapabilities
    effectivePagingCapabilities(boolean blocksAvailable) {
        var declared = backendLifecycle.capabilities();
        if (blocksAvailable == declared.blockTerrainPaging()) {
            return declared;
        }
        return new com.teenkung.packforge.paging.internal.mc26_3.render.AtlasPagingCapabilities(
                blocksAvailable,
                blocksAvailable ? declared.maximumBlockPages() : 1,
                declared.maximumItemPages(),
                declared.maximumParticlePages(),
                declared.generationSafe(),
                declared.pbrCompanionsSupported(),
                declared.translucentTerrainStrategy()
        );
    }

    public Optional<CompletableFuture<SpriteLoader.Preparations>> tryLoad(
            Identifier loaderTexture,
            int maximumEdge,
            ResourceManager resources,
            Identifier definitionId,
            int requestedMipLevel,
            java.util.concurrent.Executor executor,
            Set<MetadataSectionType<?>> metadata
    ) {
        ResourcePackUnboundedReloadContext context = contexts.get(resources);
        AtlasFamily family = AtlasFamilyRegistry.byDefinition(definitionId).orElse(null);
        if (context == null
                || family == null
                || !family.canonicalTextureId().equals(loaderTexture)
                || !context.expectedFamilies().contains(family)) {
            return Optional.empty();
        }
        if (!context.claim(family, definitionId, loaderTexture)) {
            return Optional.of(CompletableFuture.failedFuture(
                    new IllegalStateException("Atlas family interception was rejected: " + family.id())));
        }
        DebugLimitSnapshot debugLimit = context.debugLimits(maximumEdge);
        return Optional.of(loader.load(
                family,
                resources,
                definitionId,
                debugLimit.effectiveMaximumTextureEdge(),
                requestedMipLevel,
                executor,
                metadata,
                context
        ));
    }

    /** Sole paging owner; called from AtlasManager$AtlasEntry.scheduleLoad. */
    public Optional<CompletableFuture<SpriteLoader.Preparations>> interceptAtlasEntryLoad(
            TextureAtlas atlas,
            AtlasManager.AtlasConfig config,
            ResourceManager resources,
            java.util.concurrent.Executor executor,
            int requestedMipLevel
    ) {
        int effectiveRequestedMip = config.createMipmaps() ? requestedMipLevel : 0;
        return tryLoad(atlas.location(), atlas.maxSupportedTextureSize(), resources,
                config.definitionLocation(), effectiveRequestedMip, executor, config.additionalMetadata());
    }

    public void closeInterceptionWindow(ResourceManager resources) {
        ResourcePackUnboundedReloadContext context = contexts.get(resources);
        if (context != null) {
            context.closeInterceptionWindow();
        }
    }

    public Optional<PagedAtlasPlan> findPlan(SpriteLoader.Preparations preparations) {
        synchronized (contexts) {
            return contexts.values().stream()
                    .map(context -> context.findPlan(preparations))
                    .flatMap(Optional::stream)
                    .findFirst();
        }
    }

    public void upload(
            TextureAtlas canonicalAtlas,
            SpriteLoader.Preparations incoming,
            Consumer<SpriteLoader.Preparations> canonicalUpload
    ) {
        ResourcePackUnboundedReloadContext context = contextFor(incoming).orElse(null);
        if (context == null) {
            canonicalUpload.accept(incoming);
            return;
        }
        PagedAtlasPlan plan = context.findPlan(incoming).orElseThrow();
        if (!canonicalAtlas.location().equals(plan.family().canonicalTextureId())) {
            throw new IllegalStateException("Logical preparations reached the wrong canonical atlas");
        }
        PendingPagedUpload pending = context.beginPendingUpload(plan);
        try {
            for (PhysicalAtlasPage page : plan.extraPages()) {
                context.planningControl().checkDeadline();
                TextureAtlas staged = new TextureAtlas(net.minecraft.client.Minecraft.getInstance().getTextureManager(), page.textureId());
                pending.addStagedPage(page.textureId(), staged);
                staged.upload(page.preparations());
                context.pageUploaded(
                        plan.family(),
                        page.pageIndex() + 1,
                        memoryEstimator.estimatePageBytes(
                                page.width(), page.height(), plan.quality().mipLevel())
                );
                page.preparations().regions().values().forEach(sprite ->
                        com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime.record(
                                com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAudit.RouteStage.MESH_UPLOADED,
                                sprite.contents().name().toString(),
                                page.pageIndex(),
                                page.textureId().toString(),
                                plan.family().terrainFamily() ? "terrain" : "atlas",
                                "physical atlas page uploaded"
                        ));
            }
            context.planningControl().checkDeadline();
            canonicalUpload.accept(plan.pageZero().preparations());
            context.pageUploaded(
                    plan.family(),
                    1,
                    memoryEstimator.estimatePageBytes(
                            plan.pageZero().width(), plan.pageZero().height(), plan.quality().mipLevel())
            );
            plan.pageZero().preparations().regions().values().forEach(sprite ->
                    com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime.record(
                            com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAudit.RouteStage.MESH_UPLOADED,
                            sprite.contents().name().toString(),
                            0,
                            plan.family().canonicalTextureId().toString(),
                            plan.family().terrainFamily() ? "terrain" : "atlas",
                            "canonical atlas page uploaded"
                    ));
            pending.markCanonicalUploadSuccessful();
            context.uploadCompleted(plan.family());
        } catch (RuntimeException | Error failure) {
            context.fail(failure);
            throw failure;
        }
    }

    public CompletableFuture<Void> finishReload(
            ResourceManager resources,
            CompletableFuture<Void> reloadFuture
    ) {
        ResourcePackUnboundedReloadContext context = contexts.get(resources);
        if (context == null) {
            return reloadFuture;
        }
        return reloadFuture.whenComplete((ignored, failure) -> {
            try {
                if (failure == null) {
                    if (context.phase() != ReloadPhase.NOOP) {
                        if (!context.beginCommit()) {
                            return;
                        }
                        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
                        context.commit(
                                java.util.Objects.requireNonNull(textureManager, "textureManager"),
                                AtlasPageRegistry.instance(),
                                backendLifecycle
                        );
                        singleApplyGate.commit(resources);
                        successfulReloadListener.accept(context);
                    }
                } else {
                    context.fail(failure);
                }
            } catch (RuntimeException | Error completionFailure) {
                context.fail(completionFailure);
                throw completionFailure;
            } finally {
                latestCompletedAttempt.set(context);
                attemptCompletedListener.accept(context);
                contexts.remove(resources);
                singleApplyGate.finish(resources);
                TerrainSemanticUsageCoordinator.instance().finish(context.externalReloadIdentity());
            }
        });
    }

    public void close() {
        synchronized (contexts) {
            contexts.values().forEach(context -> context.fail(
                    new IllegalStateException("Client atlas coordinator closed")
            ));
            contexts.clear();
        }
        latestCompletedAttempt.set(null);
        singleApplyGate.resetForTests();
        AtlasPageRegistry.instance().clear();
        AtlasGenerationRetirement.clear();
        com.teenkung.packforge.paging.internal.mc26_3.render.AtlasFamilyRenderTypes
                .clearPhysicalPageCaches();
    }

    public static int currentAnisotropyBit() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.textureFiltering().get() != TextureFilteringMethod.ANISOTROPIC) {
            return 0;
        }
        return minecraft.options.maxAnisotropyBit().get();
    }

    public SingleApplyGate.Snapshot singleApplySnapshot() {
        return singleApplyGate.snapshot();
    }

    public LateTranslucentViolationTracker.Snapshot lateTranslucentViolationSnapshot() {
        return LateTranslucentViolationTracker.snapshot();
    }

    public static boolean configuredOwner(AtlasFamilyKey family) {
        EffectiveResourcePackUnboundedConfig current = INSTANCE.config;
        if (current == null || !current.enabled()) {
            return false;
        }
        return enabledFamilies(current).stream().anyMatch(candidate -> candidate.id().equals(family));
    }

    private Optional<ResourcePackUnboundedReloadContext> contextFor(
            SpriteLoader.Preparations preparations
    ) {
        synchronized (contexts) {
            return contexts.values().stream()
                    .filter(context -> context.findPlan(preparations).isPresent())
                    .findFirst();
        }
    }

    private ResourcePackUnboundedReloadContext attemptForGeneration(long generation) {
        ResourcePackUnboundedReloadContext completed = latestCompletedAttempt.get();
        if (completed != null && completed.generation() == generation) {
            return completed;
        }
        synchronized (contexts) {
            return contexts.values().stream()
                    .filter(context -> context.generation() == generation)
                    .findFirst()
                    .orElse(null);
        }
    }

    private static Set<AtlasFamily> enabledFamilies(EffectiveResourcePackUnboundedConfig config) {
        if (!config.enabled()) {
            return Set.of();
        }
        Set<AtlasFamily> result = new LinkedHashSet<>();
        if (config.targets().blocks()) {
            result.add(AtlasFamilyRegistry.BLOCKS);
        }
        if (config.targets().items()) {
            result.add(AtlasFamilyRegistry.ITEMS);
        }
        if (config.targets().particles()) {
            result.add(AtlasFamilyRegistry.PARTICLES);
        }
        return Set.copyOf(result);
    }
}
