package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.core.control.PlanningControl;
import com.teenkung.packforge.paging.internal.core.policy.OptionalMemoryBudget;
import com.teenkung.packforge.paging.internal.mc26_3.render.AtlasPagingCapabilities;
import com.teenkung.packforge.paging.internal.mc26_3.config.EffectiveResourcePackUnboundedConfig;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasDiagnosticEvent;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasAttemptProgressSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasAttemptProgressTracker;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.FamilyProgressSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.FamilyProgressState;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class ResourcePackUnboundedReloadContext implements AutoCloseable {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final PreparableReloadListener.StateKey<ResourcePackUnboundedReloadContext> STATE_KEY =
            new PreparableReloadListener.StateKey<>();

    private final long generation;
    private final ResourceManager resourceManager;
    private final EffectiveResourcePackUnboundedConfig config;
    private final Set<AtlasFamily> expectedFamilies;
    private final boolean terrainPagingAvailable;
    private final AtlasPagingCapabilities pagingCapabilities;
    private final PagedAtlasPlanner planner;
    private final AtlasIntegrationSnapshot integrations;
    private final ExternalReloadIdentity externalReloadIdentity;
    private final TerrainSemanticUsageAttempt semanticUsageAttempt;
    private final Map<AtlasFamily, DecodedAtlasInput> decodedInputs = new ConcurrentHashMap<>();
    private final CompletableFuture<Map<AtlasFamily, PagedAtlasPlan>> jointPlanFuture = new CompletableFuture<>();
    private final LogicalPreparationsIndex<SpriteLoader.Preparations, PagedAtlasPlan> preparationIndex =
            new LogicalPreparationsIndex<>();
    private final Map<AtlasFamily, PendingPagedUpload> pendingUploads = new ConcurrentHashMap<>();
    private final AtomicReference<ReloadPhase> phase = new AtomicReference<>(ReloadPhase.CREATED);
    private final AtomicReference<AttemptHealth> health = new AtomicReference<>(AttemptHealth.IN_PROGRESS);
    private final AtlasAttemptProgressTracker progress;
    private static final int MAX_EVENTS = 128;
    private final ConcurrentLinkedQueue<AtlasDiagnosticEvent> events = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean planningStarted = new AtomicBoolean();
    private final Map<AtlasFamily, FamilyInterceptionRecord> interceptions = new ConcurrentHashMap<>();
    private final Map<AtlasFamily, FamilyProgressState> familyProgress = new ConcurrentHashMap<>();
    private final AtomicBoolean interceptionWindowClosed = new AtomicBoolean();
    private final PlanningControl planningControl;
    private final AtomicBoolean cleanupScheduled = new AtomicBoolean();
    private final AtomicBoolean commitStarted = new AtomicBoolean();
    private volatile CompletableFuture<Void> planningHandle = CompletableFuture.completedFuture(null);
    private volatile DebugLimitSnapshot debugLimits;
    private volatile String failureMessage = "";
    private volatile long committedGenerationBefore;
    private volatile long committedGenerationAfter;
    private int droppedEvents;

    public ResourcePackUnboundedReloadContext(
            long generation,
            ResourceManager resourceManager,
            EffectiveResourcePackUnboundedConfig config,
            Set<AtlasFamily> expectedFamilies,
            boolean terrainPagingAvailable,
            PagedAtlasPlanner planner,
            DebugLimitSnapshot debugLimits
    ) {
        this(generation, resourceManager, config, expectedFamilies, terrainPagingAvailable,
                AtlasPagingCapabilities.dynamic(terrainPagingAvailable, false), planner, debugLimits,
                legacyIdentity(generation),
                ResourcePackUnboundedServiceImpl.instance().snapshotRegistrations(),
                completedBootstrapAttempt(generation));
    }

    public ResourcePackUnboundedReloadContext(
            long generation,
            ResourceManager resourceManager,
            EffectiveResourcePackUnboundedConfig config,
            Set<AtlasFamily> expectedFamilies,
            boolean terrainPagingAvailable,
            AtlasPagingCapabilities pagingCapabilities,
            PagedAtlasPlanner planner,
            DebugLimitSnapshot debugLimits
    ) {
        this(generation, resourceManager, config, expectedFamilies, terrainPagingAvailable,
                pagingCapabilities, planner, debugLimits, legacyIdentity(generation),
                ResourcePackUnboundedServiceImpl.instance().snapshotRegistrations(),
                completedBootstrapAttempt(generation));
    }

    public ResourcePackUnboundedReloadContext(
            long generation,
            ResourceManager resourceManager,
            EffectiveResourcePackUnboundedConfig config,
            Set<AtlasFamily> expectedFamilies,
            boolean terrainPagingAvailable,
            AtlasPagingCapabilities pagingCapabilities,
            PagedAtlasPlanner planner,
            DebugLimitSnapshot debugLimits,
            ExternalReloadIdentity externalReloadIdentity,
            AtlasIntegrationSnapshot integrations,
            TerrainSemanticUsageAttempt semanticUsageAttempt
    ) {
        if (generation < 0) {
            throw new IllegalArgumentException("generation must not be negative");
        }
        this.generation = generation;
        this.resourceManager = Objects.requireNonNull(resourceManager, "resourceManager");
        this.config = Objects.requireNonNull(config, "config");
        this.expectedFamilies = Set.copyOf(expectedFamilies);
        this.terrainPagingAvailable = terrainPagingAvailable;
        this.pagingCapabilities = Objects.requireNonNull(pagingCapabilities, "pagingCapabilities");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.debugLimits = Objects.requireNonNull(debugLimits, "debugLimits");
        this.externalReloadIdentity = Objects.requireNonNull(externalReloadIdentity, "externalReloadIdentity");
        this.integrations = Objects.requireNonNull(integrations, "integrations");
        this.semanticUsageAttempt = Objects.requireNonNull(semanticUsageAttempt, "semanticUsageAttempt");
        this.planningControl = new PlanningControl(
                Duration.ofSeconds(config.performance().hardTimeoutSeconds()),
                Duration.ZERO, 0);
        this.committedGenerationBefore = AtlasPageRegistry.instance().generation();
        this.committedGenerationAfter = committedGenerationBefore;
        this.progress = new AtlasAttemptProgressTracker(generation, this.expectedFamilies.size(),
                committedGenerationBefore, this.expectedFamilies.isEmpty() ? "BYPASS" : "PAGING");
        com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime.begin(generation);
        this.expectedFamilies.forEach(family -> {
            interceptions.put(family, FamilyInterceptionRecord.expected(family));
            familyProgress.put(family, new FamilyProgressState(family));
        });
        emit("", "CONTEXT_CREATED", "Created atlas reload attempt");
        emit("", "DEBUG_LIMITS_RESOLVED", "Resolved immutable debug atlas limits");
        publishProgress("", "CREATED");
    }

    public long generation() {
        return generation;
    }

    public ExternalReloadIdentity externalReloadIdentity() {
        return externalReloadIdentity;
    }

    public ResourceManager resourceManager() {
        return resourceManager;
    }

    public EffectiveResourcePackUnboundedConfig config() {
        return config;
    }

    public Set<AtlasFamily> expectedFamilies() {
        return expectedFamilies;
    }

    public ReloadPhase phase() {
        return phase.get();
    }

    public AttemptHealth health() { return health.get(); }

    public long attemptId() { return generation; }

    /** Returns false when an already-completed reload hook tries to commit again. */
    public boolean beginCommit() { return commitStarted.compareAndSet(false, true); }

    public String failureMessage() { return failureMessage; }

    public long committedGenerationBefore() { return committedGenerationBefore; }

    public long committedGenerationAfter() { return committedGenerationAfter; }

    public int droppedEventCount() { return droppedEvents; }

    public AtlasAttemptProgressSnapshot progressSnapshot() { return progress.snapshot(); }

    public PlanningControl planningControl() { return planningControl.shared(); }

    /** Used only by the debug baseline path; it deliberately owns no atlas family. */
    public synchronized void markPagingBypassed() {
        emit("", "PAGING_BYPASSED", "Paging was deliberately bypassed by debug JVM property");
        publishProgress("", "BYPASSED");
    }

    public synchronized void backendActivationAcknowledged() {
        AttemptHealth currentHealth = health.get();
        if (currentHealth == AttemptHealth.FAILED
                || currentHealth == AttemptHealth.UNHEALTHY_ADAPTER) {
            return;
        }
        event(AtlasDiagnosticEvent.info(
                "", generation, "BACKEND_ACTIVATION_ACKNOWLEDGED",
                "Renderer backend acknowledged the committed atlas generation"
        ));
        publishProgress("", "BACKEND_ACKNOWLEDGED");
    }

    public synchronized void backendActivationFailed(Throwable failure) {
        Objects.requireNonNull(failure, "failure");
        if (committedGenerationAfter != generation) {
            return;
        }
        health.set(AttemptHealth.UNHEALTHY_ADAPTER);
        failureMessage = failure.getClass().getSimpleName() + ": " + failure.getMessage();
        event(AtlasDiagnosticEvent.error(
                "", generation, "BACKEND_ACTIVATION_FAILED", failureMessage
        ));
        publishProgress("", "BACKEND_FAILED");
    }

    public DebugLimitSnapshot debugLimits(int hardwareEdge) {
        DebugLimitSnapshot current = debugLimits;
        if (current != null) return current;
        DebugLimitSnapshot captured = DebugLimitSnapshot.capture(
                hardwareEdge, config.pages().memoryBudget().explicitBytes().orElse(0L));
        debugLimits = captured;
        return captured;
    }

    public Map<AtlasFamily, FamilyInterceptionRecord> interceptions() { return Map.copyOf(interceptions); }

    public synchronized boolean claim(AtlasFamily family, Identifier definition, Identifier texture) {
        FamilyInterceptionRecord before = interceptions.get(family);
        if (before == null) return false;
        int invocations = before.hookInvocations() + 1;
        if (invocations != 1) {
            interceptions.put(family, new FamilyInterceptionRecord(family, invocations,
                    FamilyInterceptionStatus.DUPLICATE_INVOCATION, "Atlas entry invoked more than once", definition, texture, 0, 0));
            fail(new IllegalStateException("Duplicate atlas entry interception for " + family.id()));
            return false;
        }
        interceptions.put(family, new FamilyInterceptionRecord(family, invocations,
                FamilyInterceptionStatus.CLAIMED, "", definition, texture, 0, 0));
        phase.compareAndSet(ReloadPhase.CREATED, ReloadPhase.INTERCEPTING);
        emit(family.id().toString(), "ATLAS_ENTRY_HOOK_INVOKED", "AtlasEntry scheduleLoad hook invoked");
        emit(family.id().toString(), "FAMILY_CLAIMED", "Claimed configured atlas family");
        publishProgress(family.id().toString(), "INTERCEPTING");
        return true;
    }

    public synchronized void closeInterceptionWindow() {
        if (!interceptionWindowClosed.compareAndSet(false, true)) return;
        emit("", "INTERCEPTION_WINDOW_CLOSED", "Closed AtlasEntry interception window");
        publishProgress("", "INTERCEPTION_WINDOW_CLOSED");
        if (expectedFamilies.isEmpty()) {
            phase.set(ReloadPhase.NOOP);
            health.set(AttemptHealth.NOOP);
            emit("", "ATTEMPT_NOOP", "No atlas families are enabled");
            publishProgress("", "NOOP");
            return;
        }
        for (FamilyInterceptionRecord record : interceptions.values()) {
            if (record.status() != FamilyInterceptionStatus.CLAIMED && record.status() != FamilyInterceptionStatus.DECODED) {
                fail(new IllegalStateException("Configured atlas family was not claimed: " + record.family().id()));
                return;
            }
        }
        tryStartPlanning();
    }

    public CompletableFuture<PagedAtlasPlan> submitDecoded(DecodedAtlasInput input) {
        Objects.requireNonNull(input, "input");
        if (!expectedFamilies.contains(input.family())) {
            input.close();
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Atlas family is not enabled for this reload")
            );
        }
        phase.set(ReloadPhase.DECODING);
        emit(input.family().id().toString(), "DECODE_STARTED", "Decoded atlas input submitted");
        DecodedAtlasInput previous = decodedInputs.putIfAbsent(input.family(), input);
        if (previous != null) {
            input.close();
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Atlas family submitted decoded contents twice")
            );
        }
        FamilyInterceptionRecord current = interceptions.get(input.family());
        if (current != null) {
            interceptions.put(input.family(), new FamilyInterceptionRecord(input.family(), current.hookInvocations(),
                    FamilyInterceptionStatus.DECODED, "", current.observedDefinition(), current.observedTexture(), input.sprites().size(), 0));
        }
        emit(input.family().id().toString(), "DECODE_COMPLETED", "Decoded atlas contents");
        publishProgress(input.family().id().toString(), "DECODE_COMPLETED");
        tryStartPlanning();
        return jointPlanFuture.thenApply(plans -> plans.get(input.family()));
    }

    public void sourceListStarted(AtlasFamily family) {
        familyProgress.get(family).sourceListStarted();
        emit(family.id().toString(), "SOURCE_LIST_STARTED", "Started atlas sprite-source listing");
        publishProgress(family.id().toString(), "SOURCE_LIST");
    }

    public void sourceListCompleted(AtlasFamily family, int loaderCount) {
        familyProgress.get(family).sourceListCompleted(loaderCount);
        emit(family.id().toString(), "SOURCE_LIST_COMPLETED", "Listed " + loaderCount + " sprite source loader(s)");
        publishProgress(family.id().toString(), "DECODE_SCHEDULING");
    }

    public void decodeCompleted(AtlasFamily family, int decodedCount) {
        familyProgress.get(family).decodeCompleted(decodedCount);
        emit(family.id().toString(), "DECODE_BATCH_COMPLETED", "Decoded " + decodedCount + " sprite content(s)");
        publishProgress(family.id().toString(), "DECODING");
    }

    public void decodeFailed(AtlasFamily family) {
        familyProgress.get(family).decodeFailed();
        publishProgress(family.id().toString(), "DECODE_FAILED");
    }

    public void decodeBatchCompleted(AtlasFamily family, int completedBatches, int totalBatches,
                                     int completedItems, int totalItems) {
        familyProgress.get(family).decodeBatchCompleted(completedBatches, completedItems, totalItems);
        if (completedBatches == 1 || completedBatches == totalBatches || completedBatches % 10 == 0) {
            emit(family.id().toString(), "DECODE_BATCH_PROGRESS", "Decoded batch " + completedBatches + "/"
                    + totalBatches + " (" + completedItems + "/" + totalItems + " loaders)");
        }
        publishProgress(family.id().toString(), "DECODING");
    }

    public void index(PagedAtlasPlan plan) {
        preparationIndex.put(plan.logicalPreparations(), plan);
    }

    public java.util.Optional<PagedAtlasPlan> findPlan(SpriteLoader.Preparations preparations) {
        return preparationIndex.get(preparations);
    }

    public PendingPagedUpload beginPendingUpload(PagedAtlasPlan plan) {
        PendingPagedUpload pending = new PendingPagedUpload(plan);
        PendingPagedUpload previous = pendingUploads.putIfAbsent(plan.family(), pending);
        if (previous != null) {
            throw new IllegalStateException("Atlas family already has a pending upload");
        }
        familyProgress.get(plan.family()).uploadStarted(plan.pages().size());
        publishProgress(plan.family().id().toString(), "UPLOADING");
        return pending;
    }

    public void pageUploaded(AtlasFamily family, int pageIndex, long bytes) {
        familyProgress.get(family).pageUploaded(pageIndex, bytes);
        publishProgress(family.id().toString(), "UPLOADING");
    }

    public void uploadCompleted(AtlasFamily family) {
        familyProgress.get(family).uploadCompleted();
        publishProgress(family.id().toString(), "UPLOAD_COMPLETED");
    }

    public Collection<PendingPagedUpload> pendingUploads() {
        return List.copyOf(pendingUploads.values());
    }

    public void event(AtlasDiagnosticEvent event) {
        if (events.size() < MAX_EVENTS) {
            events.add(event);
        } else {
            droppedEvents++;
        }
    }

    public List<AtlasDiagnosticEvent> events() {
        return List.copyOf(events);
    }

    public synchronized void commit(
            TextureManager textureManager,
            AtlasPageRegistry registry,
            AtlasBackendLifecycle backendLifecycle
    ) {
        long commitStartedNanos = System.nanoTime();
        long backendStageDurationNanos = 0L;
        long backendActivationDurationNanos = 0L;
        if (phase.get() == ReloadPhase.FAILED) {
            return;
        }
        Objects.requireNonNull(backendLifecycle, "backendLifecycle");
        for (PendingPagedUpload pending : pendingUploads.values()) {
            if (!pending.canonicalUploadSuccessful()) {
                throw new IllegalStateException("Canonical upload did not complete for " + pending.plan().family().id());
            }
        }

        List<AtlasPageSnapshot> replacements = pendingUploads.values().stream()
                .map(pending -> pending.plan().snapshot(generation))
                .toList();
        if (replacements.isEmpty() || !replacements.stream().map(AtlasPageSnapshot::family).collect(java.util.stream.Collectors.toSet()).containsAll(expectedFamilies)) {
            throw new IllegalStateException("Refusing partial or empty atlas transaction");
        }
        committedGenerationBefore = registry.generation();
        registry.validateTransaction(generation, replacements);
        emit("", "TRANSACTION_VALIDATED", "Validated complete atlas transaction");
        publishProgress("", "COMMITTING");
        AtlasPageRegistry.RegistryCommitResult transaction = null;
        List<Identifier> registeredTextureIds = new ArrayList<>();
        try {
            long backendStageStartedNanos = System.nanoTime();
            backendLifecycle.stage(generation, replacements);
            backendStageDurationNanos = System.nanoTime() - backendStageStartedNanos;
            emit("", "BACKEND_ACTIVATION_REQUESTED", "Staged renderer backend generation");

            for (PendingPagedUpload pending : pendingUploads.values()) {
                for (PhysicalAtlasPage page : pending.plan().extraPages()) {
                    TextureAtlas staged = Objects.requireNonNull(
                            pending.stagedAtlases().get(page.textureId()),
                            "Missing staged physical page"
                    );
                    textureManager.register(page.textureId(), staged);
                    registeredTextureIds.add(page.textureId());
                    page.markRegistered(staged);
                }
            }
            emit("", "UPLOAD_STAGED", "Registered staged physical atlas textures");
            phase.set(ReloadPhase.COMMITTING);
            transaction = registry.commitTransaction(generation, replacements, Set.of());
            AtlasGenerationRetirement.stage(generation, textureManager, transaction.previous());
            emit("", "REGISTRY_COMMITTED", "Published atomic atlas registry generation");
            long backendActivationStartedNanos = System.nanoTime();
            backendLifecycle.activate(generation);
            backendActivationDurationNanos = System.nanoTime() - backendActivationStartedNanos;
            ResourcePackUnboundedServiceImpl.instance().publish(replacements);
            com.teenkung.packforge.paging.internal.mc26_3.render.AtlasFamilyRenderTypes.clearPhysicalPageCaches();
            committedGenerationAfter = generation;
            phase.set(ReloadPhase.COMMITTED);
            health.set(AttemptHealth.SUCCESS);
            long commitDurationNanos = System.nanoTime() - commitStartedNanos;
            long finalBackendStageDurationNanos = backendStageDurationNanos;
            long finalBackendActivationDurationNanos = backendActivationDurationNanos;
            familyProgress.values().forEach(state -> state.committed(
                    commitDurationNanos,
                    finalBackendStageDurationNanos,
                    finalBackendActivationDurationNanos
            ));
            publishProgress("", "COMMITTED");
            clearTemporaryState();
        } catch (RuntimeException | Error failure) {
            backendLifecycle.rollback(generation, failure);
            AtlasGenerationRetirement.rollback(generation);
            if (transaction != null) {
                registry.rollback(transaction);
            }
            for (int index = registeredTextureIds.size() - 1; index >= 0; index--) {
                textureManager.release(registeredTextureIds.get(index));
            }
            Set<Identifier> releasedIds = Set.copyOf(registeredTextureIds);
            pendingUploads.values().forEach(pending -> releasePending(pending, releasedIds));
            health.set(AttemptHealth.UNHEALTHY_ADAPTER);
            failureMessage = failure.getClass().getSimpleName() + ": " + failure.getMessage();
            throw failure;
        }
    }

    public synchronized void fail(Throwable failure) {
        if (phase.getAndSet(ReloadPhase.FAILED) == ReloadPhase.FAILED) {
            return;
        }
        planningControl.cancel("Reload attempt failed: " + failure.getClass().getSimpleName());
        semanticUsageAttempt.fail(failure);
        pendingUploads.values().forEach(ResourcePackUnboundedReloadContext::releasePending);
        jointPlanFuture.completeExceptionally(failure);
        health.compareAndSet(AttemptHealth.IN_PROGRESS, AttemptHealth.FAILED);
        health.compareAndSet(AttemptHealth.DEGRADED, AttemptHealth.FAILED);
        failureMessage = failure.getClass().getSimpleName() + ": " + failure.getMessage();
        emit("", "ATTEMPT_FAILED", failureMessage);
        publishProgress("", "FAILED");
        closeAfterWorkersQuiesce();
    }

    long validateReplacement() {
        var plans = jointPlanFuture.getNow(null);
        if (plans == null || !plans.containsKey(AtlasFamilyRegistry.BLOCKS)) {
            throw new IllegalStateException("Block atlas plan missing at preparation barrier");
        }
        long bytes = plans.values().stream().mapToLong(PagedAtlasPlan::estimatedBytes).reduce(0L, Math::addExact);
        long active = AtlasPageRegistry.instance().snapshot(AtlasFamilyRegistry.BLOCKS)
                .map(AtlasPageSnapshot::estimatedBytes).orElse(0L);
        long budget = DebugAtlasLimit.resolveMemoryBudget(config.pages().memoryBudget().explicitBytes().orElse(0L),
                System.getProperty(DebugAtlasLimit.VRAM_BUDGET_PROPERTY)).bytes();
        long allowance = com.teenkung.packforge.paging.internal.core.policy.MemoryEstimator
                .replacementAllowance(budget, active, AtlasGenerationRetirement.heldBytes());
        if (bytes > allowance || AtlasGenerationRetirement.pendingGeneration() >= 0) {
            throw new AtlasCandidate.Refused("Replacement needs " + bytes + " bytes with allowance " + allowance
                    + ", pending generation " + AtlasGenerationRetirement.pendingGeneration());
        }
        return bytes;
    }

    private void tryStartPlanning() {
        if (!interceptionWindowClosed.get() || decodedInputs.size() != expectedFamilies.size()
                || !planningStarted.compareAndSet(false, true)) {
            return;
        }
        DecodedAtlasInput trigger = decodedInputs.values().stream().findFirst().orElseThrow();
        CompletableFuture<Void> handle = new CompletableFuture<>();
        planningHandle = handle;
        CompletableFuture<TerrainSemanticUsageSnapshot> semanticFuture =
                expectedFamilies.contains(AtlasFamilyRegistry.BLOCKS)
                        ? semanticUsageAttempt.snapshot()
                        : CompletableFuture.completedFuture(TerrainSemanticUsageSnapshot.bootstrap());
        emit("", "MODEL_SEMANTIC_WAIT_STARTED",
                "Waiting for block-root terrain semantic analysis before planning");
        semanticFuture.whenCompleteAsync((semanticUsage, semanticFailure) -> {
            try {
                if (semanticFailure != null) {
                    throw new IllegalStateException(
                            "Terrain semantic analysis failed before atlas planning",
                            semanticFailure
                    );
                }
                emit("", "MODEL_SEMANTIC_ANALYSIS_COMPLETED",
                        "Completed block-root terrain semantic analysis");
                phase.set(ReloadPhase.PLANNING);
                emit("", "PLANNING_STARTED", "Started joint atlas planning");
                publishProgress("", "PLANNING");
                DebugLimitSnapshot limits = debugLimits(trigger.hardwareMaximumEdge());
                OptionalMemoryBudget memoryBudget = limits.effectiveAtlasMemoryBudgetBytes() > 0
                        ? OptionalMemoryBudget.explicit(limits.effectiveAtlasMemoryBudgetBytes())
                        : OptionalMemoryBudget.driverManaged();
                long remainingMemory = memoryBudget.explicitBytes().orElse(0L);
                if (!memoryBudget.driverManagedMode()) {
                    long active = AtlasPageRegistry.instance().snapshot(AtlasFamilyRegistry.BLOCKS)
                            .map(AtlasPageSnapshot::estimatedBytes).orElse(0L);
                    remainingMemory = com.teenkung.packforge.paging.internal.core.policy.MemoryEstimator
                            .replacementAllowance(remainingMemory, active, AtlasGenerationRetirement.heldBytes());
                }
                Map<AtlasFamily, PagedAtlasPlan> plans = new LinkedHashMap<>();
                FluidSpriteDiscoveryCache.Snapshot fluidSprites =
                        FluidSpriteDiscoveryCache.instance().snapshot();
                int anisotropyBit = ResourcePackUnboundedReloadCoordinator.currentAnisotropyBit();
                List<AtlasFamily> planningOrder = AtlasFamilyRegistry.ALL.stream()
                        .filter(expectedFamilies::contains)
                        .toList();
                Map<AtlasFamily, Long> minimumReservations = new LinkedHashMap<>();
                if (!memoryBudget.driverManagedMode()) {
                    for (AtlasFamily family : planningOrder) {
                        minimumReservations.put(family, planner.minimumMemoryReservationBytes(
                                Objects.requireNonNull(decodedInputs.get(family)), config, anisotropyBit));
                    }
                    long totalReservation = minimumReservations.values().stream()
                            .mapToLong(Long::longValue).reduce(0L, Math::addExact);
                    if (totalReservation > remainingMemory) {
                        throw new AtlasCandidate.Refused("Decoded atlas families need at least "
                                + totalReservation + " bytes but the explicit budget is " + remainingMemory);
                    }
                    emit("", "FAMILY_MEMORY_PREFLIGHT",
                            "Reserved unscaled minimum memory for " + planningOrder.size() + " decoded atlas families");
                } else {
                    emit("", "FAMILY_MEMORY_DRIVER_MANAGED",
                            "No artificial managed-atlas memory ceiling is active");
                }
                for (int familyIndex = 0; familyIndex < planningOrder.size(); familyIndex++) {
                    AtlasFamily family = planningOrder.get(familyIndex);
                    DecodedAtlasInput input = Objects.requireNonNull(decodedInputs.get(family));
                    FamilyProgressState progressState = familyProgress.get(family);
                    progressState.planningStarted();
                    long mipObservationStartedNanos = System.nanoTime();
                    boolean familyTerrainPaging = !family.terrainFamily() || terrainPagingAvailable;
                    long futureReservation = 0L;
                    OptionalMemoryBudget familyMemory = OptionalMemoryBudget.driverManaged();
                    if (!memoryBudget.driverManagedMode()) {
                        futureReservation = planningOrder.subList(familyIndex + 1, planningOrder.size()).stream()
                                .mapToLong(minimumReservations::get).reduce(0L, Math::addExact);
                        long available = remainingMemory - futureReservation;
                        if (available < minimumReservations.get(family)) {
                            throw new AtlasCandidate.Refused("Cannot preserve explicit memory reservation for "
                                    + family.id() + " and remaining atlas families");
                        }
                        familyMemory = OptionalMemoryBudget.explicit(available);
                    }
                    PagedAtlasPlan plan = planner.plan(
                            input,
                            generation,
                            config,
                            anisotropyBit,
                            familyMemory,
                            familyTerrainPaging,
                            pagingCapabilities.maximumPages(family.id()),
                            integrations,
                            fluidSprites,
                            semanticUsage,
                            planningControl.forFamily(Duration.ZERO)
                    );
                    plans.put(family, plan);
                    progressState.planned(plan);
                    plan.logicalPreparations().readyForUpload().whenComplete((ignored, failure) ->
                            progressState.mipCompleted(System.nanoTime() - mipObservationStartedNanos));
                    if (!memoryBudget.driverManagedMode()) {
                        remainingMemory -= plan.estimatedBytes();
                        if (remainingMemory < 0) {
                            throw new AtlasCandidate.Refused("Combined atlas plans exceed explicit memory budget");
                        }
                    }
                    FamilyInterceptionRecord record = interceptions.get(family);
                    interceptions.put(family, new FamilyInterceptionRecord(family, record.hookInvocations(),
                            FamilyInterceptionStatus.PLANNED, "", record.observedDefinition(), record.observedTexture(),
                            record.decodedSpriteCount(), plan.pages().size()));
                    emit(family.id().toString(), "FAMILY_PLANNED",
                            "Planned " + plan.pages().size() + " physical page(s)");
                    publishProgress(family.id().toString(), "FAMILY_PLANNED");
                }
                phase.set(ReloadPhase.READY_FOR_UPLOAD);
                emit("", "PLANNING_COMPLETED", "Completed joint atlas planning");
                publishProgress("", "READY_FOR_UPLOAD");
                jointPlanFuture.complete(Map.copyOf(plans));
                handle.complete(null);
            } catch (Throwable failure) {
                handle.completeExceptionally(failure);
                fail(failure);
            }
        }, trigger.executor());
    }

    private static ExternalReloadIdentity legacyIdentity(long generation) {
        return new ExternalReloadIdentity(generation, "legacy-constructor");
    }

    private static TerrainSemanticUsageAttempt completedBootstrapAttempt(long generation) {
        TerrainSemanticUsageAttempt attempt = new TerrainSemanticUsageAttempt(
                legacyIdentity(generation),
                List.of()
        );
        attempt.complete(TerrainSemanticUsageSnapshot.bootstrap());
        return attempt;
    }

    @Override
    public void close() {
        if (phase.get() == ReloadPhase.COMMITTED || phase.get() == ReloadPhase.NOOP) {
            return;
        }
        fail(new IllegalStateException("Reload context closed"));
    }

    private void closeAfterWorkersQuiesce() {
        if (!cleanupScheduled.compareAndSet(false, true)) return;
        planningHandle.handle((ignored, workerFailure) -> null).thenRun(() -> {
            decodedInputs.values().forEach(DecodedAtlasInput::close);
            clearTemporaryState();
        });
    }

    private void emit(String family, String code, String message) {
        event(AtlasDiagnosticEvent.info(family, generation, code, message));
    }

    private void publishProgress(String activeFamily, String stage) {
        List<FamilyProgressSnapshot> families = interceptions.values().stream()
                .map(record -> familyProgress.get(record.family()).snapshot(
                        record, config.performance().plannerMaxCorrectionRounds()))
                .toList();
        int claimed = (int) interceptions.values().stream()
                .filter(record -> record.status().ordinal() >= FamilyInterceptionStatus.CLAIMED.ordinal()).count();
        int decoded = (int) interceptions.values().stream()
                .filter(record -> record.status().ordinal() >= FamilyInterceptionStatus.DECODED.ordinal()).count();
        int planned = (int) interceptions.values().stream()
                .filter(record -> record.status().ordinal() >= FamilyInterceptionStatus.PLANNED.ordinal()).count();
        int uploaded = pendingUploads.size();
        int committed = health.get() == AttemptHealth.SUCCESS ? expectedFamilies.size() : 0;
        progress.transition(phase.get().name(), health.get().name(), activeFamily, stage,
                interceptionWindowClosed.get(), claimed, decoded, planned, uploaded, committed,
                committedGenerationBefore, committedGenerationAfter, "", families);
    }

    private void retireDisabledFamilies(
            TextureManager textureManager,
            AtlasPageRegistry registry,
            Map<AtlasFamily, AtlasPageSnapshot> previousSnapshots
    ) {
        for (AtlasFamily family : AtlasFamilyRegistry.ALL) {
            if (expectedFamilies.contains(family)) {
                continue;
            }
            AtlasPageSnapshot previous = previousSnapshots.get(family);
            if (previous == null) {
                continue;
            }
            for (PhysicalAtlasPage page : previous.pages().subList(1, previous.pages().size())) {
                releaseRegistered(textureManager, page);
            }
            registry.retire(family, generation);
        }
    }

    private static void releaseReplacedSpriteData(
            TextureManager textureManager,
            Map<AtlasFamily, AtlasPageSnapshot> previousSnapshots,
            List<AtlasPageSnapshot> replacements
    ) {
        for (AtlasPageSnapshot replacement : replacements) {
            AtlasPageSnapshot previous = previousSnapshots.get(replacement.family());
            if (previous == null) {
                continue;
            }
            Set<Identifier> replacementIds = replacement.pages().stream()
                    .skip(1)
                    .map(PhysicalAtlasPage::textureId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            for (PhysicalAtlasPage oldPage : previous.pages().subList(1, previous.pages().size())) {
                TextureAtlas oldAtlas = oldPage.registeredAtlas();
                if (!replacementIds.contains(oldPage.textureId())) {
                    textureManager.release(oldPage.textureId());
                }
                if (oldAtlas != null) {
                    // Same-ID pages were closed by register; obsolete pages by release.
                    oldAtlas.clearTextureData();
                }
            }
        }
    }

    private static void releaseRegistered(TextureManager textureManager, PhysicalAtlasPage page) {
        TextureAtlas atlas = page.registeredAtlas();
        textureManager.release(page.textureId());
        if (atlas != null) {
            // Release/close GPU state before closing the SpriteContents owned by the page.
            atlas.clearTextureData();
        }
    }

    private static void releasePending(PendingPagedUpload pending) {
        releasePending(pending, Set.of());
    }

    private static void releasePending(PendingPagedUpload pending, Set<Identifier> alreadyReleased) {
        if (!pending.markClosed()) {
            return;
        }
        for (Map.Entry<Identifier, TextureAtlas> entry : pending.stagedAtlases().entrySet()) {
            if (alreadyReleased.contains(entry.getKey())) {
                continue;
            }
            TextureAtlas atlas = entry.getValue();
            atlas.close();
            atlas.clearTextureData();
        }
    }

    private void clearTemporaryState() {
        preparationIndex.clear();
        decodedInputs.clear();
        pendingUploads.clear();
    }
}
