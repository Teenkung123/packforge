package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasPageSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.DebugLimitSnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.PhysicalAtlasPage;
import com.teenkung.packforge.paging.internal.mc26_3.config.EffectiveResourcePackUnboundedConfig;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record AtlasDiagnosticReport(
        int schemaVersion,
        Instant generatedAt,
        SessionReport session,
        AttemptReport attempt,
        AtlasAttemptProgressSnapshot progress,
        DebugLimitsReport debugLimits,
        ManagedMemoryReport managedMemory,
        RuntimeInfo runtime,
        Map<String, String> detectedMods,
        String rendererBackend,
        EffectiveResourcePackUnboundedConfig effectiveConfig,
        List<String> selectedResourcePacks,
        HooksReport hooks,
        PhysicalBindingReport physicalBinding,
        SingleApplyReport singleApply,
        LateTranslucentReport lateTranslucent,
        ScaleAlphaReport scaleAlpha,
        TerrainRouteAudit.Snapshot terrainRouteAudit,
        Map<String, Map<String, String>> backendActivation,
        List<String> warnings,
        List<FamilyReport> families,
        List<AtlasDiagnosticEvent> events,
        int droppedEventCount
) {
    public AtlasDiagnosticReport {
        detectedMods = Map.copyOf(detectedMods);
        selectedResourcePacks = List.copyOf(selectedResourcePacks);
        backendActivation = backendActivation.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> Map.copyOf(entry.getValue())
                ));
        warnings = List.copyOf(warnings);
        families = List.copyOf(families);
        events = List.copyOf(events);
    }

    public static FamilyReport family(AtlasPageSnapshot snapshot) {
        return new FamilyReport(
                snapshot.family().id().toString(),
                snapshot.logicalSprites().size(),
                snapshot.pages().size(),
                snapshot.pages().stream().map(AtlasDiagnosticReport::page).toList(),
                snapshot.estimatedBytes(),
                snapshot.fallbackApplied(),
                snapshot.qualityDecision(),
                snapshot.scaleDecisions(),
                snapshot.fidelityState().name(),
                snapshot.scaleDecisions().stream()
                        .flatMap(decision -> decision.sprites().stream())
                        .distinct().count()
        );
    }

    public static DebugLimitsReport debugLimits(DebugLimitSnapshot limits) {
        return new DebugLimitsReport(
                limits.hardwareMaximumTextureEdge(),
                limits.requestedMaximumEdge(),
                limits.effectiveMaximumTextureEdge(),
                limits.configuredAtlasMemoryBudgetBytes() / 1024L / 1024L,
                limits.requestedMemoryBudgetBytes() == null
                        ? null
                        : limits.requestedMemoryBudgetBytes() / 1024L / 1024L,
                limits.effectiveAtlasMemoryBudgetBytes() / 1024L / 1024L,
                limits.edgeOverrideApplied(),
                limits.memoryOverrideApplied(),
                limits.edgeOverrideInvalid(),
                limits.memoryOverrideInvalid(),
                limits.rawRequestedMaximumEdge(),
                limits.rawRequestedMemoryBudgetMiB(),
                limits.effectiveAtlasMemoryBudgetBytes() == 0 ? "driver_managed" : "explicit"
        );
    }

    private static PageReport page(PhysicalAtlasPage page) {
        long area = (long) page.width() * page.height();
        long usedArea = page.preparations().regions().values().stream()
                .mapToLong(sprite -> (long) sprite.contents().width() * sprite.contents().height())
                .sum();
        double fillRatio = area == 0 ? 0.0 : (double) usedArea / area;
        return new PageReport(
                page.pageIndex(),
                page.textureId().toString(),
                page.width(),
                page.height(),
                page.preparations().mipLevel(),
                page.preparations().regions().size(),
                fillRatio,
                estimatePageBytes(page)
        );
    }

    private static long estimatePageBytes(PhysicalAtlasPage page) {
        long baseBytes = (long) page.width() * page.height() * 4L;
        long mipBytes = 0L;
        long levelBytes = baseBytes;
        for (int level = 0; level < page.preparations().mipLevel(); level++) {
            levelBytes = Math.max(4L, levelBytes / 4L);
            mipBytes += levelBytes;
        }
        return baseBytes + mipBytes;
    }

    public record AttemptReport(
            long attemptId,
            long externalReloadId,
            String packFingerprint,
            String phase,
            String health,
            long committedGenerationBefore,
            long committedGenerationAfter,
            String failureType,
            String failureMessage
    ) {
    }

    public record SessionReport(
            String sessionId,
            Instant processStartedAt
    ) {
    }

    public record DebugLimitsReport(
            int hardwareMaximumTextureEdge,
            Integer requestedMaximumTextureEdge,
            int effectiveMaximumTextureEdge,
            long configuredMemoryBudgetMiB,
            Long requestedMemoryBudgetMiB,
            long effectiveMemoryBudgetMiB,
            boolean edgeOverrideApplied,
            boolean memoryOverrideApplied,
            boolean edgeOverrideInvalid,
            boolean memoryOverrideInvalid,
            String rawMaximumTextureEdge,
            String rawMemoryBudgetMiB,
            String memoryBudgetMode
    ) {
    }

    public record ManagedMemoryReport(
            long baseColorAtlasBytes,
            long estimatedPbrCompanionBytes,
            long otherManagedAtlasBytes,
            long totalManagedAtlasBytes,
            String memoryBudgetMode,
            Long explicitBudgetBytes
    ) {
    }

    public record HooksReport(
            Map<String, Boolean> selectedMixins,
            Map<String, Long> appliedRuntimeHooks,
            Map<String, Map<String, String>> families
    ) {
        public HooksReport {
            selectedMixins = Map.copyOf(selectedMixins);
            appliedRuntimeHooks = Map.copyOf(appliedRuntimeHooks);
            families = families.entrySet().stream().collect(
                    java.util.stream.Collectors.toUnmodifiableMap(
                            Map.Entry::getKey,
                            entry -> Map.copyOf(entry.getValue())
                    )
            );
        }
    }

    public record RuntimeInfo(
            String minecraftVersion,
            String loader,
            String javaVersion,
            String modVersion
    ) {
    }

    public record PhysicalBindingReport(
            long generation,
            long managedMaterialCount,
            long managedPageZeroMaterialCount,
            long managedSidePageMaterialCount,
            long materialTextureMismatchCount,
            long canonicalFallbackForSidePageCount,
            long staleMaterialGenerationCount,
            long particleLayerCount,
            long particleLayerTextureMismatchCount,
            long spriteIdPhysicalRouteCount,
            long spriteIdLogicalMismatchCount,
            long nonChunkSubmissionCount,
            long nonChunkPageSubmissionCount,
            long nonChunkQuadCount,
            long nonChunkBlockBindingMismatchCount,
            Map<String, Long> routeEvidence,
            List<BindingViolationReport> violations,
            EntityRouteReport entityRoutes
    ) {
        public PhysicalBindingReport {
            routeEvidence = Map.copyOf(routeEvidence);
            violations = List.copyOf(violations);
        }
    }

    public record EntityRouteReport(
            Map<String, Long> routeCoverage,
            long modelSubmissions,
            long modelPartSubmissions,
            long overlaySubmissions,
            long alreadyPhysicalSubmissions,
            long retexturedSubmissions,
            long pageZeroSubmissions,
            long unmanagedSubmissions,
            long unsupportedRouteCount,
            long ambiguousTextureSlotCount,
            long textureMismatchCount,
            long blockModelCentralSubmissions,
            long movingBlockSubmissions,
            long crumblingRetextures,
            long outlineRetextures,
            long externalStandardApiSubmissions,
            long spriteIdPhysicalRenderType,
            long spriteIdPageZeroRenderType,
            long ordinaryItemPhysicalMaterial,
            long nonChunkBlockPhysicalGroup,
            long movingBlockPhysicalGroup,
            long explicitAdapterRetexture,
            long managedSidePageOriginalFallback,
            long unmanagedEntityPass,
            long ambiguousDeclaredRoute,
            long staleDeclaredRoute,
            long droppedVanillaSubmissions,
            Map<Long, Long> renderTypeCacheEntriesByGeneration,
            List<EntityRouteEvidenceReport> samples
    ) {
        public EntityRouteReport {
            routeCoverage = Map.copyOf(routeCoverage);
            renderTypeCacheEntriesByGeneration = Map.copyOf(renderTypeCacheEntriesByGeneration);
            samples = List.copyOf(samples);
        }
    }

    public record EntityRouteEvidenceReport(
            String route,
            String outcome,
            String spriteId,
            String family,
            long generation,
            int pageIndex,
            String logicalTextureId,
            String expectedPhysicalTextureId,
            String originalRenderType,
            String originalTextureBindings,
            String selectedRenderType,
            String selectedTextureBindings,
            String threadName,
            String providerId
    ) {
    }

    public record BindingViolationReport(
            String route,
            String spriteId,
            String family,
            long generation,
            int pageIndex,
            String logicalTextureId,
            String physicalTextureId,
            float u0,
            float u1,
            float v0,
            float v1,
            String selectedTextureId,
            String reason,
            String threadName
    ) {
    }

    public record SingleApplyReport(
            long totalPrepareCalls,
            long totalContextsCreated,
            long totalCommits,
            long activeReloads,
            long latestExternalReloadId,
            String latestPackFingerprint,
            long latestPrepareCalls,
            long latestContextsCreated,
            long latestCommits,
            long automaticReloadRequestCount
    ) {
    }

    public record LateTranslucentReport(
            String packFingerprint,
            long externalReloadAttempts,
            long violationCount,
            boolean terrainPagingDisabled,
            List<String> pinHints
    ) {
        public LateTranslucentReport {
            pinHints = List.copyOf(pinHints);
        }
    }

    public record ScaleAlphaReport(
            long generation,
            long scaledSpriteCount,
            long opaqueSourceCount,
            long cutoutSourceCount,
            long translucentSourceCount,
            long alphaClassMismatchCount,
            List<ScaleAlphaDecisionReport> decisions
    ) {
        public ScaleAlphaReport {
            decisions = List.copyOf(decisions);
        }
    }

    public record ScaleAlphaDecisionReport(
            String spriteId,
            int divisor,
            String sourceAlphaClass,
            String resultAlphaClass
    ) {
    }

    public record FamilyReport(
            String family,
            int logicalSpriteCount,
            int pageCount,
            List<PageReport> pages,
            long estimatedBytes,
            boolean fallbackApplied,
            String qualityDecision,
            List<ScaleDecision> scaleDecisions,
            String fidelityState,
            long scaledSpriteCount
    ) {
        public FamilyReport {
            pages = List.copyOf(pages);
            scaleDecisions = List.copyOf(scaleDecisions);
        }
    }

    public record PageReport(
            int pageIndex,
            String textureId,
            int width,
            int height,
            int mipLevel,
            int spriteCount,
            double fillRatio,
            long estimatedBytes
    ) {
    }
}
