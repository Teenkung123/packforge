package com.teenkung.packforge.paging.internal.api;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Reflectively discoverable static facade for optional companions such as PackForge.
 * The loader module installs the live implementation during client bootstrap.
 */
public final class ResourcePackUnboundedApi {

    public static final String API_CLASS =
            "com.teenkung.packforge.paging.internal.api.ResourcePackUnboundedApi";
    private static final AtomicReference<ResourcePackUnboundedService> SERVICE =
            new AtomicReference<>(UnavailableService.INSTANCE);

    private ResourcePackUnboundedApi() {
    }

    public static void install(ResourcePackUnboundedService service) {
        Objects.requireNonNull(service, "service");
        if (!SERVICE.compareAndSet(UnavailableService.INSTANCE, service)) {
            throw new IllegalStateException("ResourcePack Unbounded API is already installed");
        }
    }

    public static void uninstall(ResourcePackUnboundedService service) {
        SERVICE.compareAndSet(Objects.requireNonNull(service, "service"), UnavailableService.INSTANCE);
    }

    public static boolean available() {
        return SERVICE.get() != UnavailableService.INSTANCE;
    }

    public static AtlasOwnershipQuery ownership(AtlasFamilyKey family) {
        return SERVICE.get().ownership(family);
    }

    public static AtlasOwnershipQuery ownership(ResourceKey canonicalAtlasTexture) {
        return ownership(new AtlasFamilyKey(canonicalAtlasTexture));
    }

    public static Optional<ResourcePackUnboundedService.PageAssignment> assignment(
            AtlasFamilyKey family,
            ResourceKey sprite
    ) {
        return SERVICE.get().assignment(family, sprite);
    }

    public static void registerPins(AtlasPinDeclaration declaration) {
        SERVICE.get().registerPins(declaration);
    }

    public static void registerCoherentGroup(CoherenceDeclaration declaration) {
        SERVICE.get().registerCoherentGroup(declaration);
    }

    public static void registerFallbackService(FallbackResizeService provider) {
        SERVICE.get().registerFallbackService(provider);
    }

    public static void registerTerrainSemanticAdvisor(TerrainSemanticAdvisor advisor) {
        SERVICE.get().registerTerrainSemanticAdvisor(advisor);
    }

    public static void registerRenderRouteAdvisor(AtlasRenderRouteAdvisor advisor) {
        SERVICE.get().registerRenderRouteAdvisor(advisor);
    }

    private enum UnavailableService implements ResourcePackUnboundedService {
        INSTANCE;

        @Override
        public AtlasOwnershipQuery ownership(AtlasFamilyKey family) {
            Objects.requireNonNull(family, "family");
            return new AtlasOwnershipQuery(false, false, false, 0);
        }

        @Override
        public Optional<PageAssignment> assignment(AtlasFamilyKey family, ResourceKey sprite) {
            Objects.requireNonNull(family, "family");
            Objects.requireNonNull(sprite, "sprite");
            return Optional.empty();
        }

        @Override
        public Map<ResourceKey, PageAssignment> assignments(AtlasFamilyKey family) {
            Objects.requireNonNull(family, "family");
            return Map.of();
        }

        @Override
        public void registerPins(AtlasPinDeclaration declaration) {
            throw unavailable();
        }

        @Override
        public void registerCoherentGroup(CoherenceDeclaration declaration) {
            throw unavailable();
        }

        @Override
        public void registerFallbackService(FallbackResizeService provider) {
            throw unavailable();
        }

        @Override
        public void registerTerrainSemanticAdvisor(TerrainSemanticAdvisor advisor) {
            throw unavailable();
        }

        @Override
        public void registerRenderRouteAdvisor(AtlasRenderRouteAdvisor advisor) {
            throw unavailable();
        }

        @Override
        public Subscription subscribe(Consumer<DiagnosticSummary> listener) {
            throw unavailable();
        }

        private static IllegalStateException unavailable() {
            return new IllegalStateException("ResourcePack Unbounded loader bootstrap is not installed");
        }
    }
}
