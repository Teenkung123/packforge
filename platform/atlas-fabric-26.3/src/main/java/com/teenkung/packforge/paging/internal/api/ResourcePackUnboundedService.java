package com.teenkung.packforge.paging.internal.api;

import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Stable public integration surface. Registrations made after planning starts apply
 * to the next reload generation.
 */
public interface ResourcePackUnboundedService {

    AtlasOwnershipQuery ownership(AtlasFamilyKey family);

    Optional<PageAssignment> assignment(AtlasFamilyKey family, ResourceKey sprite);

    Map<ResourceKey, PageAssignment> assignments(AtlasFamilyKey family);

    void registerPins(AtlasPinDeclaration declaration);

    void registerCoherentGroup(CoherenceDeclaration declaration);

    void registerFallbackService(FallbackResizeService provider);

    void registerTerrainSemanticAdvisor(TerrainSemanticAdvisor advisor);

    void registerRenderRouteAdvisor(AtlasRenderRouteAdvisor advisor);

    Subscription subscribe(Consumer<DiagnosticSummary> listener);

    record PageAssignment(int pageIndex, int x, int y, int width, int height) {
        public PageAssignment {
            if (pageIndex < 0 || x < 0 || y < 0 || width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Invalid page assignment");
            }
        }
    }

    record DiagnosticSummary(
            AtlasFamilyKey family,
            long generation,
            boolean configuredOwner,
            boolean activePaged,
            int pageCount,
            long allocatedBytes,
            int scaledSprites,
            String qualityDecision
    ) {
    }

    @FunctionalInterface
    interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}
