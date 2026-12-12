package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamilyRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasGenerationRetirement;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageRegistry;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AttemptHealth;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.FamilyInterceptionRecord;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.PhysicalAtlasPage;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadContext;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadCoordinator;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.config.EffectiveResourcePackUnboundedConfig;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasDiagnosticReport;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasReportWriter;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.InProgressAtlasReportWriter;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.AtlasSummaryFormatter;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.RuntimeHookAudit;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAudit;
import com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.ScaleAlphaAudit;
import com.teenkung.packforge.paging.internal.mc26_3.render.RenderBindingAudit;
import com.teenkung.packforge.paging.internal.mc26_3.render.PhysicalRenderTypeRetexturer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

final class FabricDiagnosticsRuntime {

    private static final DateTimeFormatter DUMP_TIME =
            DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss").withZone(ZoneOffset.UTC);
    private static final String PROCESS_SESSION_ID = java.util.UUID.randomUUID().toString();
    private static final Instant PROCESS_STARTED_AT = Instant.now();

    private final FabricPlatformEnvironment environment;
    private final EarlyCompatibilitySnapshot compatibility;
    private final Path gameDirectory;
    private final AtlasReportWriter reportWriter = new AtlasReportWriter();
    private final InProgressAtlasReportWriter inProgressWriter = new InProgressAtlasReportWriter();
    private final ScheduledExecutorService diagnosticsExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "rpu-diagnostics");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<Long, ScheduledFuture<?>> activeReportTasks = new ConcurrentHashMap<>();
    private final AtlasSummaryFormatter summaryFormatter = new AtlasSummaryFormatter();
    private final AtomicReference<EffectiveResourcePackUnboundedConfig> config;
    private final AtomicReference<ResourcePackUnboundedReloadContext> lastAttempt =
            new AtomicReference<>();
    private final AtomicReference<Path> lastReport = new AtomicReference<>();

    FabricDiagnosticsRuntime(
            FabricPlatformEnvironment environment,
            EarlyCompatibilitySnapshot compatibility,
            EffectiveResourcePackUnboundedConfig initialConfig
    ) {
        this.environment = environment;
        this.compatibility = compatibility;
        this.gameDirectory = FabricLoader.getInstance().getGameDir();
        this.config = new AtomicReference<>(initialConfig);
        try {
            int quarantined = inProgressWriter.quarantineStaleOnStartup(
                    gameDirectory,
                    PROCESS_SESSION_ID
            );
            if (quarantined > 0) {
                ResourcePackUnboundedFabricClient.LOGGER.warn(
                        "Quarantined {} stale in-progress atlas report(s) from a prior session",
                        quarantined
                );
            }
        } catch (IOException failure) {
            ResourcePackUnboundedFabricClient.LOGGER.warn(
                    "Could not quarantine stale in-progress atlas reports",
                    failure
            );
        }
        ResourcePackUnboundedReloadCoordinator.instance().setAttemptCreatedListener(this::onAttemptCreated);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            for (var snapshot : ResourcePackUnboundedReloadCoordinator.instance().activeAttemptSnapshots()) {
                try {
                    inProgressWriter.write(gameDirectory, snapshot);
                } catch (IOException | RuntimeException ignored) {
                    // Shutdown must not block client termination or perform renderer work.
                }
            }
        }, "rpu-diagnostics-shutdown"));
    }

    void updateConfig(EffectiveResourcePackUnboundedConfig newConfig) {
        config.set(newConfig);
    }

    void onAttemptCompleted(ResourcePackUnboundedReloadContext context) {
        lastAttempt.set(context);
        List<AtlasPageSnapshot> snapshots = currentSnapshots();
        String summary = formatAttempt(context, snapshots);
        if (context.health() == AttemptHealth.SUCCESS
                || context.health() == AttemptHealth.NOOP) {
            ResourcePackUnboundedFabricClient.LOGGER.info("\n{}", summary.stripTrailing());
        } else {
            ResourcePackUnboundedFabricClient.LOGGER.error("\n{}", summary.stripTrailing());
        }
        if (Boolean.getBoolean(ResourcePackUnboundedFabricClient.MIXIN_SMOKE_PROPERTY)
                && (context.health() == AttemptHealth.SUCCESS
                || context.health() == AttemptHealth.NOOP)) {
            Minecraft.getInstance().execute(() -> {
                ResourcePackUnboundedFabricClient.LOGGER.info(
                        ResourcePackUnboundedFabricClient.MIXIN_SMOKE_READY_MARKER
                );
                Minecraft.getInstance().stop();
            });
        }

        ScheduledFuture<?> task = activeReportTasks.remove(context.attemptId());
        if (task != null) task.cancel(false);
        diagnosticsExecutor.execute(() -> {
            try {
                if (context.config().diagnostics().writeJsonReportAfterReload()
                        || (context.health() != AttemptHealth.SUCCESS
                        && context.health() != AttemptHealth.NOOP)) {
                    Path path = writeReport(context);
                    ResourcePackUnboundedFabricClient.LOGGER.info("Wrote atlas report to {}", path);
                }
            } catch (IOException | RuntimeException failure) {
                ResourcePackUnboundedFabricClient.LOGGER.error("Could not finalize atlas diagnostics", failure);
            } finally {
                try {
                    inProgressWriter.delete(gameDirectory, context.attemptId());
                } catch (IOException cleanupFailure) {
                    ResourcePackUnboundedFabricClient.LOGGER.error(
                            "Could not remove terminal in-progress atlas report",
                            cleanupFailure
                    );
                }
            }
        });
    }

    void onBackendStateChanged(ResourcePackUnboundedReloadContext context) {
        lastAttempt.set(context);
        if (context.health() == AttemptHealth.UNHEALTHY_ADAPTER) {
            ResourcePackUnboundedFabricClient.LOGGER.error(
                    "Renderer backend activation failed for atlas attempt {}: {}",
                    context.attemptId(), context.failureMessage()
            );
        } else {
            ResourcePackUnboundedFabricClient.LOGGER.info(
                    "Renderer backend acknowledged atlas attempt {}", context.attemptId()
            );
        }
        if (context.config().diagnostics().writeJsonReportAfterReload()
                || context.health() == AttemptHealth.UNHEALTHY_ADAPTER) {
            try {
                Path path = writeReport();
                ResourcePackUnboundedFabricClient.LOGGER.info(
                        "Updated atlas report after renderer backend state change: {}", path
                );
            } catch (IOException | RuntimeException failure) {
                ResourcePackUnboundedFabricClient.LOGGER.error(
                        "Could not update atlas report after renderer backend state change", failure
                );
            }
        }
    }

    List<String> statusLines() {
        EffectiveResourcePackUnboundedConfig current = config.get();
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        ResourcePackUnboundedReloadContext attempt = lastAttempt.get();
        List<String> lines = new ArrayList<>();
        lines.add("ResourcePack Unbounded: enabled=" + current.enabled()
                + ", backend=" + compatibility.activationPlan().terrainBackend()
                + ", committedGeneration=" + registry.generation());
        ResourcePackUnboundedReloadCoordinator.instance().activeAttemptSnapshot().ifPresent(active ->
                lines.add("active attempt=" + active.attemptId() + ", stage=" + active.activeStage()
                        + ", family=" + active.activeFamily() + ", elapsedMs=" + active.elapsedNanos() / 1_000_000L
                        + ", claimed/decoded/planned=" + active.claimedFamilyCount() + "/"
                        + active.decodedFamilyCount() + "/" + active.plannedFamilyCount()));
        if (attempt == null) {
            lines.add("latest attempt: none");
        } else {
            var limits = attempt.debugLimits(RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize());
            long seen = attempt.interceptions().values().stream()
                    .filter(record -> record.hookInvocations() > 0)
                    .count();
            long claimed = attempt.interceptions().values().stream()
                    .filter(record -> record.status().ordinal()
                            >= com.teenkung.packforge.paging.internal.mc26_3.atlas.FamilyInterceptionStatus.CLAIMED.ordinal())
                    .count();
            lines.add("latest attempt=" + attempt.attemptId()
                    + ", phase=" + attempt.phase()
                    + ", health=" + attempt.health()
                    + (attempt.failureMessage().isBlank() ? "" : ", failure=" + attempt.failureMessage()));
            lines.add("edge hardware/requested/effective="
                    + limits.hardwareMaximumTextureEdge() + "/"
                    + display(limits.requestedMaximumEdge()) + "/"
                    + limits.effectiveMaximumTextureEdge());
            lines.add(limits.effectiveAtlasMemoryBudgetBytes() == 0
                    ? "managed atlas memory budget=driver-managed (no RPU hard ceiling)"
                    : "budget MiB configured/requested/effective="
                    + limits.configuredAtlasMemoryBudgetBytes() / 1024L / 1024L + "/"
                    + displayMiB(limits.requestedMemoryBudgetBytes()) + "/"
                    + limits.effectiveAtlasMemoryBudgetBytes() / 1024L / 1024L);
            lines.add("families expected/seen/claimed="
                    + attempt.expectedFamilies().size() + "/" + seen + "/" + claimed);
        }
        environment.loadedModVersions().entrySet().stream()
                .filter(entry -> entry.getKey().equals("sodium")
                        || entry.getKey().equals("iris")
                        || entry.getKey().equals("lithium")
                        || entry.getKey().equals("packforge"))
                .forEach(entry -> lines.add(entry.getKey() + "=" + entry.getValue()));
        for (var family : AtlasFamilyRegistry.ALL) {
            registry.snapshot(family).ifPresent(snapshot -> lines.add(
                    family.id() + ": pages=" + snapshot.pages().size()
                            + ", sprites=" + snapshot.logicalSprites().size()
                            + ", bytes=" + snapshot.estimatedBytes()
                            + ", quality=" + snapshot.qualityDecision()
                            + ", fidelity=" + snapshot.fidelityState()
            ));
        }
        FabricOptionalCompatBootstrap.diagnostics(environment, compatibility).forEach((adapter, values) ->
                lines.add(adapter + ": " + values.entrySet().stream()
                        .map(entry -> entry.getKey() + "=" + entry.getValue())
                        .collect(java.util.stream.Collectors.joining(", ")))
        );
        lines.add("retirementPendingGeneration=" + AtlasGenerationRetirement.pendingGeneration());
        RenderBindingAudit.Snapshot binding = RenderBindingAudit.snapshot();
        lines.add("physicalBinding generation/materials/page0/side/mismatches="
                + binding.generation() + "/" + binding.materials() + "/" + binding.pageZeroMaterials()
                + "/" + binding.sidePageMaterials() + "/" + binding.materialTextureMismatchCount());
        lines.add("entityRoutes model/modelPart/overlay/retextured/unsupported/mismatch="
                + binding.entityModelSubmissions() + "/"
                + binding.entityModelPartSubmissions() + "/"
                + binding.entityOverlaySubmissions() + "/"
                + binding.entityRetexturedSubmissions() + "/"
                + binding.entityUnsupportedRouteCount() + "/"
                + binding.entityTextureMismatchCount());
        lines.add("movingBlockRouteCoverage=" + binding.movingBlockSubmissions()
                + ", standardExternalRouteCoverage=" + binding.externalStandardApiSubmissions()
                + ", renderTypeCacheEntriesByGeneration="
                + PhysicalRenderTypeRetexturer.cacheEntriesByGeneration());
        var singleApply = ResourcePackUnboundedReloadCoordinator.instance().singleApplySnapshot();
        lines.add("singleApply latestExternalReload/prepare/context/commit/automatic="
                + singleApply.latestExternalReloadId() + "/" + singleApply.latestPrepareCalls() + "/"
                + singleApply.latestContextsCreated() + "/" + singleApply.latestCommits() + "/"
                + singleApply.automaticReloadRequests());
        var late = ResourcePackUnboundedReloadCoordinator.instance().lateTranslucentViolationSnapshot();
        lines.add("lateTranslucent violations/pins/terrainDisabled="
                + late.violationCount() + "/" + late.pinHints().size() + "/" + late.terrainPagingDisabled());
        var route = com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime.snapshot();
        lines.add("terrainRouteAudit sampling/events/dropped="
                + route.samplingStatus() + "/" + route.events().size() + "/" + route.droppedEvents());
        compatibility.activationPlan().diagnostics().forEach(message -> lines.add("compatibility: " + message));
        current.warnings().forEach(message -> lines.add("config: " + message));
        return lines;
    }

    List<String> verifyLines() {
        return verifyLines(false);
    }

    List<String> verifyLines(boolean requireLossless) {
        List<String> failures = new ArrayList<>();
        ResourcePackUnboundedReloadContext attempt = lastAttempt.get();
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        if (attempt == null) {
            failures.add("No completed atlas attempt");
        } else if (attempt.health() != AttemptHealth.SUCCESS) {
            failures.add("Latest attempt health is " + attempt.health());
        }
        List<AtlasPageSnapshot> snapshots = currentSnapshots();
        if (snapshots.isEmpty()) {
            failures.add("Committed atlas registry is empty");
        }
        for (AtlasPageSnapshot snapshot : snapshots) {
            if (snapshot.generation() != registry.generation()) {
                failures.add("Family " + snapshot.family().id() + " has a stale generation");
            }
            snapshot.pages().forEach(page -> {
                if (attempt != null
                        && (page.width() > attempt.debugLimits(page.width()).effectiveMaximumTextureEdge()
                        || page.height() > attempt.debugLimits(page.height()).effectiveMaximumTextureEdge())) {
                    failures.add("Page exceeds the effective edge: " + page.textureId());
                }
            });
            if (requireLossless && !snapshot.fidelityState().lossless()) {
                failures.add("Family " + snapshot.family().id() + " fidelity is "
                        + snapshot.fidelityState() + " with "
                        + snapshot.scaleDecisions().size() + " recorded scale decision(s)");
            }
        }
        Map<String, Map<String, String>> adapters =
                FabricOptionalCompatBootstrap.diagnostics(environment, compatibility);
        adapters.forEach((name, values) -> {
            String status = values.getOrDefault("activationStatus", "");
            if (status.equals("UNHEALTHY") || !values.getOrDefault("lastFailure", "").isBlank()) {
                failures.add(name + " adapter is unhealthy: "
                        + values.getOrDefault("lastFailure", status));
            }
        });
        AtlasPageSnapshot blocks = snapshots.stream()
                .filter(snapshot -> snapshot.family().equals(AtlasFamilyRegistry.BLOCKS))
                .findFirst()
                .orElse(null);
        Map<String, String> sodium = adapters.get("sodium");
        if (blocks != null && blocks.pages().size() > 1 && sodium != null) {
            if (!"ACTIVE".equals(sodium.getOrDefault("activationStatus", ""))) {
                failures.add("sodium adapter has not acknowledged the managed generation");
            }
            if (!Long.toString(registry.generation()).equals(
                    sodium.getOrDefault("activeGeneration", ""))) {
                failures.add("sodium active generation does not match the atlas registry");
            }
            if (Long.parseLong(sodium.getOrDefault("routedQuads", "0")) <= 0) {
                failures.add("sodium has not routed any paged terrain quads");
            }
            if (Long.parseLong(sodium.getOrDefault("fluidModelValidations", "0")) <= 0) {
                failures.add("sodium has not validated a fluid model in the active generation");
            }
            if (Long.parseLong(sodium.getOrDefault("canonicalTranslucentPassthroughs", "0")) <= 0) {
                failures.add("sodium canonical translucent group has not reached its normal draw path");
            }
            if (Long.parseLong(sodium.getOrDefault("translucentBuildAudits", "0")) <= 0) {
                failures.add("sodium has not audited a canonical translucent chunk mesh");
            }
            if (Long.parseLong(sodium.getOrDefault("translucentMeshUploads", "0")) <= 0) {
                failures.add("sodium has not accepted a canonical translucent chunk mesh for upload");
            }
            // Counts are validated per mesh. BSP splits change post-collector
            // totals, and concurrently sampled aggregate counters are not atomic.
            if (Long.parseLong(sodium.getOrDefault("translucentBuildMismatches", "0")) > 0) {
                failures.add("sodium canonical translucent build mismatches="
                        + sodium.get("translucentBuildMismatches"));
            }
        }
        RenderBindingAudit.Snapshot binding = RenderBindingAudit.snapshot();
        if (binding.materialTextureMismatchCount() > 0) {
            failures.add("managed material texture mismatches=" + binding.materialTextureMismatchCount());
        }
        if (binding.canonicalFallbackForSidePageCount() > 0) {
            failures.add("canonical fallbacks for side-page sprites="
                    + binding.canonicalFallbackForSidePageCount());
        }
        if (binding.particleLayerTextureMismatchCount() > 0) {
            failures.add("particle layer texture mismatches="
                    + binding.particleLayerTextureMismatchCount());
        }
        if (binding.spriteIdLogicalMismatchCount() > 0) {
            failures.add("SpriteId logical/physical mismatches="
                    + binding.spriteIdLogicalMismatchCount());
        }
        if (binding.nonChunkTextureMismatchCount() > 0) {
            failures.add("non-chunk block binding mismatches="
                    + binding.nonChunkTextureMismatchCount());
        }
        if (binding.staleMaterialGenerationCount() > 0) {
            failures.add("stale material generations=" + binding.staleMaterialGenerationCount());
        }
        if (binding.entityTextureMismatchCount() > 0) {
            failures.add("entity/model texture mismatches=" + binding.entityTextureMismatchCount());
        }
        if (binding.entityUnsupportedRouteCount() > 0) {
            failures.add("unsupported side-page entity routes=" + binding.entityUnsupportedRouteCount());
        }
        if (binding.entityAmbiguousTextureSlotCount() > 0) {
            failures.add("ambiguous managed atlas texture slots="
                    + binding.entityAmbiguousTextureSlotCount());
        }
        if (binding.managedSidePageOriginalFallback() > 0) {
            failures.add("managed side-page original fallbacks="
                    + binding.managedSidePageOriginalFallback());
        }
        if (binding.ambiguousDeclaredRoute() > 0) {
            failures.add("ambiguous declared routes=" + binding.ambiguousDeclaredRoute());
        }
        if (binding.staleDeclaredRoute() > 0) {
            failures.add("stale declared routes=" + binding.staleDeclaredRoute());
        }
        if (binding.droppedVanillaSubmissions() > 0) {
            failures.add("dropped vanilla submissions="
                    + binding.droppedVanillaSubmissions());
        }
        if (!snapshots.isEmpty() && binding.generation() != registry.generation()) {
            failures.add("physical binding audit generation does not match the atlas registry");
        }
        ScaleAlphaAudit.Snapshot scaleAlpha = ScaleAlphaAudit.snapshot();
        if (scaleAlpha.alphaClassMismatchCount() > 0) {
            failures.add("sprite scaling changed alpha semantics="
                    + scaleAlpha.alphaClassMismatchCount());
        }
        if (requireLossless && scaleAlpha.scaledSpriteCount() > 0) {
            failures.add("strict lossless verification observed scale operations="
                    + scaleAlpha.scaledSpriteCount());
        }
        var coordinator = ResourcePackUnboundedReloadCoordinator.instance();
        var late = coordinator.lateTranslucentViolationSnapshot();
        if (late.violationCount() > 0) {
            failures.add("late translucent terrain violations=" + late.violationCount());
        }
        var singleApply = coordinator.singleApplySnapshot();
        if (singleApply.automaticReloadRequests() > 0) {
            failures.add("automatic resource reload requests="
                    + singleApply.automaticReloadRequests());
        }
        if (attempt != null && attempt.phase() != com.teenkung.packforge.paging.internal.mc26_3.atlas.ReloadPhase.NOOP) {
            if (singleApply.latestContextsCreated() != 1) {
                failures.add("latest external reload created "
                        + singleApply.latestContextsCreated() + " RPU contexts");
            }
            if (singleApply.latestCommits() != 1) {
                failures.add("latest external reload produced "
                        + singleApply.latestCommits() + " commits");
            }
        }
        TerrainRouteAudit.Snapshot route = TerrainRouteAuditRuntime.snapshot();
        if (blocks != null && blocks.pages().size() > 1 && sodium != null) {
            if (route.samplingStatus() == TerrainRouteAudit.SamplingStatus.NOT_SAMPLED) {
                failures.add("terrain route evidence was not sampled; enable -D"
                        + TerrainRouteAuditRuntime.PROPERTY
                        + "=<comma-separated sprite ids> and exercise the world scene");
            } else {
                List<TerrainRouteAudit.RouteStage> requiredSpriteStages = List.of(
                        TerrainRouteAudit.RouteStage.PLAN_ASSIGNED,
                        TerrainRouteAudit.RouteStage.MODEL_MATERIAL_BAKED,
                        TerrainRouteAudit.RouteStage.BUILDER_SELECTED,
                        TerrainRouteAudit.RouteStage.QUAD_EMITTED
                );
                List<TerrainRouteAudit.RouteStage> missingStages =
                        requiredSpriteStages.stream()
                                .filter(stage -> route.stageCounts().getOrDefault(stage, 0L) == 0L)
                                .toList();
                if (!missingStages.isEmpty()) {
                    failures.add("terrain route evidence is incomplete; missing stages=" + missingStages);
                }
            }
        }
        route.events().stream()
                .filter(event -> event.spriteId().contains("water_") || event.spriteId().contains("lava_"))
                .filter(event -> event.pageIndex() != 0)
                .forEach(event -> failures.add("fluid route stage " + event.stage()
                        + " used side page " + event.pageIndex() + " for " + event.spriteId()));
        String fidelitySummary = snapshots.stream()
                .map(snapshot -> snapshot.family().id() + "=" + snapshot.fidelityState())
                .collect(java.util.stream.Collectors.joining(", "));
        String routeSummary = route.samplingStatus()
                == TerrainRouteAudit.SamplingStatus.NOT_SAMPLED
                ? "Terrain route draw trace: NOT_SAMPLED"
                : "Terrain route draw trace: SAMPLED events=" + route.events().size()
                + ", dropped=" + route.droppedEvents();
        return failures.isEmpty()
                ? List.of("ResourcePack Unbounded verify"
                        + (requireLossless ? " --require-lossless" : "")
                        + ": PASS", "Fidelity: " + (fidelitySummary.isBlank() ? "unknown" : fidelitySummary),
                        routeSummary)
                : java.util.stream.Stream.concat(
                        java.util.stream.Stream.of("ResourcePack Unbounded verify"
                                + (requireLossless ? " --require-lossless" : "")
                                + ": FAIL", "Fidelity: "
                                + (fidelitySummary.isBlank() ? "unknown" : fidelitySummary), routeSummary),
                        failures.stream().map(failure -> "- " + failure)
                ).toList();
    }

    List<String> bindingAuditLines() {
        RenderBindingAudit.Snapshot binding = RenderBindingAudit.snapshot();
        List<String> lines = new ArrayList<>();
        lines.add("Physical binding audit: generation=" + binding.generation()
                + ", materials=" + binding.materials()
                + ", pageZero=" + binding.pageZeroMaterials()
                + ", sidePage=" + binding.sidePageMaterials());
        lines.add("mismatches material/canonicalFallback/particle/spriteId/stale="
                + binding.materialTextureMismatchCount() + "/"
                + binding.canonicalFallbackForSidePageCount() + "/"
                + binding.particleLayerTextureMismatchCount() + "/"
                + binding.spriteIdLogicalMismatchCount() + "/"
                + binding.staleMaterialGenerationCount());
        lines.add("nonChunk submissions/pageSubmissions/quads/mismatches="
                + binding.nonChunkSubmissions() + "/"
                + binding.nonChunkPageSubmissions() + "/"
                + binding.nonChunkQuads() + "/"
                + binding.nonChunkTextureMismatchCount());
        lines.add("entity model/modelPart/overlay/already/retextured/page0/unmanaged="
                + binding.entityModelSubmissions() + "/"
                + binding.entityModelPartSubmissions() + "/"
                + binding.entityOverlaySubmissions() + "/"
                + binding.entityAlreadyPhysicalSubmissions() + "/"
                + binding.entityRetexturedSubmissions() + "/"
                + binding.entityPageZeroSubmissions() + "/"
                + binding.entityUnmanagedSubmissions());
        lines.add("entity unsupported/ambiguous/mismatch, blockModel/moving/external="
                + binding.entityUnsupportedRouteCount() + "/"
                + binding.entityAmbiguousTextureSlotCount() + "/"
                + binding.entityTextureMismatchCount() + ", "
                + binding.blockModelCentralSubmissions() + "/"
                + binding.movingBlockSubmissions() + "/"
                + binding.externalStandardApiSubmissions());
        lines.add("ownership spriteIdPhysical/page0/item/nonChunk/moving/adapter="
                + binding.spriteIdPhysicalRenderType() + "/"
                + binding.spriteIdPageZeroRenderType() + "/"
                + binding.ordinaryItemPhysicalMaterial() + "/"
                + binding.nonChunkBlockPhysicalGroup() + "/"
                + binding.movingBlockPhysicalGroup() + "/"
                + binding.explicitAdapterRetexture());
        lines.add("ownership fallback/unmanaged/ambiguous/stale/dropped="
                + binding.managedSidePageOriginalFallback() + "/"
                + binding.unmanagedEntityPass() + "/"
                + binding.ambiguousDeclaredRoute() + "/"
                + binding.staleDeclaredRoute() + "/"
                + binding.droppedVanillaSubmissions());
        binding.routeEvidence().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> lines.add("route " + entry.getKey() + "=" + entry.getValue()));
        binding.violations().stream().limit(8).forEach(violation -> {
            var value = violation.binding();
            lines.add("violation route=" + violation.route()
                    + ", sprite=" + value.spriteId()
                    + ", family=" + value.family().id()
                    + ", generation=" + value.generation()
                    + ", page=" + value.pageIndex()
                    + ", physical=" + value.physicalTextureId()
                    + ", selected=" + violation.selectedTextureId()
                    + ", uv=" + value.u0() + ".." + value.u1()
                    + "," + value.v0() + ".." + value.v1());
        });
        if (binding.violations().isEmpty()) {
            lines.add("violations: none");
        }
        return List.copyOf(lines);
    }

    Path writeReport() throws IOException {
        ResourcePackUnboundedReloadContext attempt = lastAttempt.get();
        if (attempt == null) {
            throw new IllegalStateException("No completed atlas attempt is available to report");
        }
        return writeReport(attempt);
    }

    private Path writeReport(ResourcePackUnboundedReloadContext attempt) throws IOException {
        Map<String, Boolean> selectedMixins = new LinkedHashMap<>();
        selectedMixins.put("common", compatibility.activationPlan().common());
        selectedMixins.put("vanillaTerrain", compatibility.activationPlan().vanillaTerrain());
        selectedMixins.put("sodium", compatibility.activationPlan().sodium());
        selectedMixins.put("iris", compatibility.activationPlan().iris());
        selectedMixins.put("forceSinglePageBlocks", compatibility.activationPlan().forceSinglePageBlocks());

        Map<String, Map<String, String>> familyHooks = new LinkedHashMap<>();
        attempt.interceptions().values().stream()
                .sorted(java.util.Comparator.comparing(record -> record.family().id()))
                .forEach(record -> familyHooks.put(
                        record.family().id().toString(),
                        familyHook(record)
                ));

        String failureType = attempt.failureMessage().isBlank()
                ? ""
                : attempt.failureMessage().split(":", 2)[0];
        Map<String, String> mods = environment.loadedModVersions();
        RenderBindingAudit.Snapshot binding = RenderBindingAudit.snapshot();
        var singleApply = ResourcePackUnboundedReloadCoordinator.instance().singleApplySnapshot();
        var late = ResourcePackUnboundedReloadCoordinator.instance().lateTranslucentViolationSnapshot();
        ScaleAlphaAudit.Snapshot scaleAlpha = ScaleAlphaAudit.snapshot();
        AtlasDiagnosticReport report = new AtlasDiagnosticReport(
                9,
                Instant.now(),
                new AtlasDiagnosticReport.SessionReport(PROCESS_SESSION_ID, PROCESS_STARTED_AT),
                new AtlasDiagnosticReport.AttemptReport(
                        attempt.attemptId(),
                        attempt.externalReloadIdentity().id(),
                        attempt.externalReloadIdentity().packFingerprint(),
                        attempt.phase().name(),
                        attempt.health().name(),
                        attempt.committedGenerationBefore(),
                        attempt.committedGenerationAfter(),
                        failureType,
                        attempt.failureMessage()
                ),
                attempt.progressSnapshot(),
                AtlasDiagnosticReport.debugLimits(
                        attempt.debugLimits(RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize())
                ),
                new AtlasDiagnosticReport.ManagedMemoryReport(
                        currentSnapshots().stream().mapToLong(AtlasPageSnapshot::estimatedBytes).sum(),
                        0L,
                        0L,
                        currentSnapshots().stream().mapToLong(AtlasPageSnapshot::estimatedBytes).sum(),
                        attempt.debugLimits(RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize())
                                        .effectiveAtlasMemoryBudgetBytes() == 0
                                ? "driver_managed" : "explicit",
                        attempt.debugLimits(RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize())
                                        .effectiveAtlasMemoryBudgetBytes() == 0
                                ? null
                                : attempt.debugLimits(RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize())
                                .effectiveAtlasMemoryBudgetBytes()
                ),
                new AtlasDiagnosticReport.RuntimeInfo(
                        mods.getOrDefault("minecraft", "26.3"),
                        "fabric",
                        System.getProperty("java.version"),
                        mods.getOrDefault(ResourcePackUnboundedFabricClient.MOD_ID, "unknown")
                ),
                mods,
                compatibility.activationPlan().terrainBackend(),
                config.get(),
                List.copyOf(Minecraft.getInstance().getResourcePackRepository().getSelectedIds()),
                new AtlasDiagnosticReport.HooksReport(
                        selectedMixins,
                        RuntimeHookAudit.snapshot(),
                        familyHooks
                ),
                new AtlasDiagnosticReport.PhysicalBindingReport(
                        binding.generation(),
                        binding.materials(),
                        binding.pageZeroMaterials(),
                        binding.sidePageMaterials(),
                        binding.materialTextureMismatchCount(),
                        binding.canonicalFallbackForSidePageCount(),
                        binding.staleMaterialGenerationCount(),
                        binding.particleLayers(),
                        binding.particleLayerTextureMismatchCount(),
                        binding.spriteIdSubmissions(),
                        binding.spriteIdLogicalMismatchCount(),
                        binding.nonChunkSubmissions(),
                        binding.nonChunkPageSubmissions(),
                        binding.nonChunkQuads(),
                        binding.nonChunkTextureMismatchCount(),
                        binding.routeEvidence(),
                        binding.violations().stream().map(violation -> {
                            var value = violation.binding();
                            return new AtlasDiagnosticReport.BindingViolationReport(
                                    violation.route(),
                                    value.spriteId().toString(),
                                    value.family().id().toString(),
                                    value.generation(),
                                    value.pageIndex(),
                                    value.logicalTextureId().toString(),
                                    value.physicalTextureId().toString(),
                                    value.u0(),
                                    value.u1(),
                                    value.v0(),
                                    value.v1(),
                                    violation.selectedTextureId().toString(),
                                    violation.reason(),
                                    violation.threadName()
                            );
                        }).toList(),
                        new AtlasDiagnosticReport.EntityRouteReport(
                                binding.routeEvidence(),
                                binding.entityModelSubmissions(),
                                binding.entityModelPartSubmissions(),
                                binding.entityOverlaySubmissions(),
                                binding.entityAlreadyPhysicalSubmissions(),
                                binding.entityRetexturedSubmissions(),
                                binding.entityPageZeroSubmissions(),
                                binding.entityUnmanagedSubmissions(),
                                binding.entityUnsupportedRouteCount(),
                                binding.entityAmbiguousTextureSlotCount(),
                                binding.entityTextureMismatchCount(),
                                binding.blockModelCentralSubmissions(),
                                binding.movingBlockSubmissions(),
                                binding.crumblingRetextures(),
                                binding.outlineRetextures(),
                                binding.externalStandardApiSubmissions(),
                                binding.spriteIdPhysicalRenderType(),
                                binding.spriteIdPageZeroRenderType(),
                                binding.ordinaryItemPhysicalMaterial(),
                                binding.nonChunkBlockPhysicalGroup(),
                                binding.movingBlockPhysicalGroup(),
                                binding.explicitAdapterRetexture(),
                                binding.managedSidePageOriginalFallback(),
                                binding.unmanagedEntityPass(),
                                binding.ambiguousDeclaredRoute(),
                                binding.staleDeclaredRoute(),
                                binding.droppedVanillaSubmissions(),
                                PhysicalRenderTypeRetexturer.cacheEntriesByGeneration(),
                                binding.routeSamples().stream().map(sample ->
                                        new AtlasDiagnosticReport.EntityRouteEvidenceReport(
                                                sample.route().name(),
                                                sample.outcome().name(),
                                                sample.spriteId() == null
                                                        ? "" : sample.spriteId().toString(),
                                                sample.familyId() == null ? "" : sample.familyId(),
                                                sample.generation(),
                                                sample.pageIndex(),
                                                sample.logicalTextureId() == null
                                                        ? "" : sample.logicalTextureId().toString(),
                                                sample.expectedPhysicalTextureId() == null
                                                        ? "" : sample.expectedPhysicalTextureId().toString(),
                                                sample.originalRenderType(),
                                                sample.originalTextureBindings(),
                                                sample.selectedRenderType(),
                                                sample.selectedTextureBindings(),
                                                sample.threadName(),
                                                sample.providerId() == null ? "" : sample.providerId()
                                        )
                                ).toList()
                        )
                ),
                new AtlasDiagnosticReport.SingleApplyReport(
                        singleApply.totalPrepareCalls(),
                        singleApply.totalContextsCreated(),
                        singleApply.totalCommits(),
                        singleApply.activeReloads(),
                        singleApply.latestExternalReloadId(),
                        singleApply.latestPackFingerprint(),
                        singleApply.latestPrepareCalls(),
                        singleApply.latestContextsCreated(),
                        singleApply.latestCommits(),
                        singleApply.automaticReloadRequests()
                ),
                new AtlasDiagnosticReport.LateTranslucentReport(
                        late.packFingerprint(),
                        late.externalReloadAttempts(),
                        late.violationCount(),
                        late.terrainPagingDisabled(),
                        late.pinHints().stream().map(Object::toString).sorted().toList()
                ),
                new AtlasDiagnosticReport.ScaleAlphaReport(
                        scaleAlpha.generation(),
                        scaleAlpha.scaledSpriteCount(),
                        scaleAlpha.opaqueSourceCount(),
                        scaleAlpha.cutoutSourceCount(),
                        scaleAlpha.translucentSourceCount(),
                        scaleAlpha.alphaClassMismatchCount(),
                        scaleAlpha.decisions().stream().map(decision ->
                                new AtlasDiagnosticReport.ScaleAlphaDecisionReport(
                                        decision.spriteId(),
                                        decision.divisor(),
                                        decision.sourceAlphaClass(),
                                        decision.resultAlphaClass()
                                )
                        ).toList()
                ),
                com.teenkung.packforge.paging.internal.mc26_3.diagnostics.TerrainRouteAuditRuntime.snapshot(),
                FabricOptionalCompatBootstrap.diagnostics(environment, compatibility),
                combinedWarnings(),
                currentSnapshots().stream().map(AtlasDiagnosticReport::family).toList(),
                attempt.events(),
                attempt.droppedEventCount()
        );
        Path path = reportWriter.write(gameDirectory, report);
        lastReport.set(path);
        return path;
    }

    Path dumpPages() throws IOException {
        ResourcePackUnboundedReloadContext attempt = lastAttempt.get();
        if (attempt == null || attempt.health() != AttemptHealth.SUCCESS) {
            String reason = attempt == null
                    ? "no completed attempt"
                    : "latest attempt " + attempt.attemptId() + " is " + attempt.health()
                    + (attempt.failureMessage().isBlank() ? "" : ": " + attempt.failureMessage());
            throw new IllegalStateException("No healthy committed generation is available: " + reason);
        }
        AtlasPageRegistry registry = AtlasPageRegistry.instance();
        List<AtlasPageSnapshot> snapshots = currentSnapshots();
        if (snapshots.isEmpty()) {
            throw new IllegalStateException("Healthy attempt has no committed atlas families");
        }
        Path output = gameDirectory.resolve("debug").resolve("resourcepackunbounded")
                .resolve("generation-" + registry.generation() + "-pages-" + DUMP_TIME.format(Instant.now()));
        Files.createDirectories(output);
        int dumped = 0;
        for (AtlasPageSnapshot snapshot : snapshots) {
            Path familyDirectory = output.resolve(
                    snapshot.family().id().toString().replace(':', '_').replace('/', '_')
            );
            Files.createDirectories(familyDirectory);
            for (PhysicalAtlasPage page : snapshot.pages()) {
                Object texture = Minecraft.getInstance().getTextureManager().getTexture(page.textureId());
                if (texture instanceof TextureAtlas atlas) {
                    atlas.dumpContents(page.textureId(), familyDirectory);
                    dumped++;
                }
            }
        }
        if (dumped == 0) {
            throw new IllegalStateException("Committed page textures were not available in the texture manager");
        }
        return output;
    }

    Path lastReport() {
        return lastReport.get();
    }

    private void onAttemptCreated(ResourcePackUnboundedReloadContext context) {
        writeInProgress(context);
        long heartbeatSeconds = context.config().performance().progressHeartbeatSeconds();
        ScheduledFuture<?> task = diagnosticsExecutor.scheduleAtFixedRate(
                () -> writeInProgress(context), heartbeatSeconds, heartbeatSeconds, TimeUnit.SECONDS);
        activeReportTasks.put(context.attemptId(), task);
    }

    private void writeInProgress(ResourcePackUnboundedReloadContext context) {
        try {
            var snapshot = context.progressSnapshot();
            inProgressWriter.write(gameDirectory, snapshot);
            long elapsedSeconds = snapshot.elapsedNanos() / 1_000_000_000L;
            if (elapsedSeconds >= context.config().performance().plannerSoftWarningSeconds()) {
                ResourcePackUnboundedFabricClient.LOGGER.warn(
                        "[RPU attempt {}] family={} stage={} elapsed={}s claimed/decoded/planned={}/{}/{}",
                        snapshot.attemptId(), snapshot.activeFamily(), snapshot.activeStage(), elapsedSeconds,
                        snapshot.claimedFamilyCount(), snapshot.decodedFamilyCount(), snapshot.plannedFamilyCount());
            }
        } catch (IOException | RuntimeException failure) {
            ResourcePackUnboundedFabricClient.LOGGER.warn(
                    "Could not write in-progress atlas report for attempt {}", context.attemptId(), failure);
        }
    }

    private List<AtlasPageSnapshot> currentSnapshots() {
        return AtlasFamilyRegistry.ALL.stream()
                .map(AtlasPageRegistry.instance()::snapshot)
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    private String formatAttempt(
            ResourcePackUnboundedReloadContext context,
            List<AtlasPageSnapshot> snapshots
    ) {
        StringBuilder output = new StringBuilder();
        output.append("Resource Pack Unbounded atlas attempt ")
                .append(context.attemptId())
                .append(": ")
                .append(context.health())
                .append('\n');
        output.append("committed generation: ")
                .append(AtlasPageRegistry.instance().generation())
                .append('\n');
        output.append("backend: ")
                .append(compatibility.activationPlan().terrainBackend())
                .append('\n');
        var limits = context.debugLimits(RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize());
        output.append("hardware/requested/effective edge: ")
                .append(limits.hardwareMaximumTextureEdge()).append(" / ")
                .append(display(limits.requestedMaximumEdge())).append(" / ")
                .append(limits.effectiveMaximumTextureEdge()).append('\n');
        output.append("configured/requested/effective budget MiB: ")
                .append(limits.configuredAtlasMemoryBudgetBytes() / 1024L / 1024L).append(" / ")
                .append(displayMiB(limits.requestedMemoryBudgetBytes())).append(" / ")
                .append(limits.effectiveAtlasMemoryBudgetBytes() / 1024L / 1024L).append('\n');
        if (context.health() == AttemptHealth.SUCCESS) {
            if (snapshots.isEmpty()) {
                throw new IllegalStateException("Successful atlas attempt has no family snapshots");
            }
            output.append('\n').append(summaryFormatter.format(snapshots));
        } else if (context.health() == AttemptHealth.NOOP) {
            output.append("no-op: no configured atlas families were claimed\n");
        } else {
            output.append("failure: ").append(context.failureMessage()).append('\n');
        }
        return output.toString();
    }

    private Map<String, String> familyHook(FamilyInterceptionRecord record) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("status", record.status().name());
        values.put("hookInvocations", Integer.toString(record.hookInvocations()));
        values.put("decodedSprites", Integer.toString(record.decodedSpriteCount()));
        values.put("plannedPages", Integer.toString(record.plannedPageCount()));
        values.put("definition", record.observedDefinition() == null
                ? "" : record.observedDefinition().toString());
        values.put("texture", record.observedTexture() == null
                ? "" : record.observedTexture().toString());
        values.put("reason", record.reason());
        return Map.copyOf(values);
    }

    private List<String> combinedWarnings() {
        List<String> warnings = new ArrayList<>(config.get().warnings());
        warnings.addAll(compatibility.activationPlan().diagnostics());
        return List.copyOf(warnings);
    }

    private static String display(Object value) {
        return value == null ? "none" : value.toString();
    }

    private static String displayMiB(Long bytes) {
        return bytes == null ? "none" : Long.toString(bytes / 1024L / 1024L);
    }
}
