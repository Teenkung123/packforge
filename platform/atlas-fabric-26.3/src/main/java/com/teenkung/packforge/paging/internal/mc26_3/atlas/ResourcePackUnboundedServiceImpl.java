package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import com.teenkung.packforge.paging.internal.api.AtlasOwnershipQuery;
import com.teenkung.packforge.paging.internal.api.AtlasPinDeclaration;
import com.teenkung.packforge.paging.internal.api.AtlasRenderRouteAdvisor;
import com.teenkung.packforge.paging.internal.api.CoherenceDeclaration;
import com.teenkung.packforge.paging.internal.api.FallbackResizeService;
import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.api.ResourcePackUnboundedService;
import com.teenkung.packforge.paging.internal.api.TerrainSemanticAdvisor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class ResourcePackUnboundedServiceImpl implements ResourcePackUnboundedService {

    private static final ResourcePackUnboundedServiceImpl INSTANCE = new ResourcePackUnboundedServiceImpl();

    private final Map<AtlasFamilyKey, Set<ResourceKey>> pins = new HashMap<>();
    private final Map<AtlasFamilyKey, Map<ResourceKey, String>> coherenceGroups = new HashMap<>();
    private final List<FallbackResizeService> fallbackServices = new ArrayList<>();
    private final Map<String, TerrainSemanticAdvisor> terrainSemanticAdvisors = new LinkedHashMap<>();
    private final Map<String, AtlasRenderRouteAdvisor> renderRouteAdvisors = new LinkedHashMap<>();
    private final CopyOnWriteArrayList<Consumer<DiagnosticSummary>> listeners = new CopyOnWriteArrayList<>();

    private ResourcePackUnboundedServiceImpl() {
    }

    public static ResourcePackUnboundedServiceImpl instance() {
        return INSTANCE;
    }

    @Override
    public AtlasOwnershipQuery ownership(AtlasFamilyKey family) {
        Objects.requireNonNull(family, "family");
        Optional<AtlasPageSnapshot> snapshot = AtlasPageRegistry.instance().snapshot(family);
        return new AtlasOwnershipQuery(
                ResourcePackUnboundedReloadCoordinator.configuredOwner(family),
                snapshot.map(AtlasPageSnapshot::activePaged).orElse(false),
                snapshot.map(AtlasPageSnapshot::fallbackApplied).orElse(false),
                snapshot.map(AtlasPageSnapshot::generation).orElse(0L)
        );
    }

    @Override
    public Optional<PageAssignment> assignment(AtlasFamilyKey family, ResourceKey sprite) {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(sprite, "sprite");
        return AtlasPageRegistry.instance().snapshot(family)
                .map(snapshot -> snapshot.logicalSprite(Identifier.parse(sprite.toString())))
                .map(ResourcePackUnboundedServiceImpl::assignment);
    }

    @Override
    public Map<ResourceKey, PageAssignment> assignments(AtlasFamilyKey family) {
        Objects.requireNonNull(family, "family");
        AtlasPageSnapshot snapshot = AtlasPageRegistry.instance().snapshot(family).orElse(null);
        if (snapshot == null) {
            return Map.of();
        }
        Map<ResourceKey, PageAssignment> result = new LinkedHashMap<>();
        snapshot.logicalSprites().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> result.put(
                        ResourceKey.parse(entry.getKey().toString()),
                        assignment(entry.getValue())
                ));
        return Map.copyOf(result);
    }

    @Override
    public synchronized void registerPins(AtlasPinDeclaration declaration) {
        Objects.requireNonNull(declaration, "declaration");
        pins.computeIfAbsent(declaration.family(), ignored -> new LinkedHashSet<>())
                .addAll(declaration.sprites());
    }

    @Override
    public synchronized void registerCoherentGroup(CoherenceDeclaration declaration) {
        Objects.requireNonNull(declaration, "declaration");
        Map<ResourceKey, String> familyGroups =
                coherenceGroups.computeIfAbsent(declaration.family(), ignored -> new HashMap<>());
        for (ResourceKey sprite : declaration.sprites()) {
            String previous = familyGroups.putIfAbsent(sprite, declaration.groupId());
            if (previous != null && !previous.equals(declaration.groupId())) {
                throw new IllegalArgumentException(
                        sprite + " is already registered in coherent group " + previous
                );
            }
        }
    }

    @Override
    public synchronized void registerFallbackService(FallbackResizeService provider) {
        Objects.requireNonNull(provider, "provider");
        if (fallbackServices.stream().anyMatch(existing -> existing.providerId().equals(provider.providerId()))) {
            throw new IllegalArgumentException("Fallback provider ID is already registered: " + provider.providerId());
        }
        fallbackServices.add(provider);
    }

    @Override
    public synchronized void registerTerrainSemanticAdvisor(TerrainSemanticAdvisor advisor) {
        Objects.requireNonNull(advisor, "advisor");
        String advisorId = requireAdvisorText(advisor.advisorId(), "advisorId");
        requireAdvisorText(advisor.version(), "advisor version");
        if (terrainSemanticAdvisors.putIfAbsent(advisorId, advisor) != null) {
            throw new IllegalArgumentException("Terrain semantic advisor ID is already registered: " + advisorId);
        }
    }

    @Override
    public synchronized void registerRenderRouteAdvisor(AtlasRenderRouteAdvisor advisor) {
        Objects.requireNonNull(advisor, "advisor");
        String advisorId = requireAdvisorText(advisor.advisorId(), "advisorId");
        requireAdvisorText(advisor.version(), "advisor version");
        if (renderRouteAdvisors.putIfAbsent(advisorId, advisor) != null) {
            throw new IllegalArgumentException("Render route advisor ID is already registered: " + advisorId);
        }
    }

    @Override
    public Subscription subscribe(Consumer<DiagnosticSummary> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
        return () -> listeners.remove(listener);
    }

    public synchronized AtlasIntegrationSnapshot snapshotRegistrations() {
        Map<AtlasFamilyKey, Set<ResourceKey>> pinCopy = new HashMap<>();
        pins.forEach((family, sprites) -> pinCopy.put(family, Set.copyOf(sprites)));
        Map<AtlasFamilyKey, Map<ResourceKey, String>> groupCopy = new HashMap<>();
        coherenceGroups.forEach((family, groups) -> groupCopy.put(family, Map.copyOf(groups)));
        return new AtlasIntegrationSnapshot(
                pinCopy,
                groupCopy,
                fallbackServices,
                List.copyOf(terrainSemanticAdvisors.values()),
                List.copyOf(renderRouteAdvisors.values())
        );
    }

    public void publish(List<AtlasPageSnapshot> snapshots) {
        for (AtlasPageSnapshot snapshot : snapshots) {
            DiagnosticSummary summary = new DiagnosticSummary(
                    snapshot.family().id(),
                    snapshot.generation(),
                    true,
                    snapshot.activePaged(),
                    snapshot.pages().size(),
                    snapshot.estimatedBytes(),
                    snapshot.fallbackApplied() ? 1 : 0,
                    snapshot.qualityDecision()
            );
            listeners.forEach(listener -> listener.accept(summary));
        }
    }

    private static PageAssignment assignment(TextureAtlasSprite sprite) {
        int page = AtlasPageRegistry.instance().pageIndexOf(sprite.atlasLocation());
        if (page < 0) {
            throw new IllegalStateException("Sprite points to an unregistered physical atlas page");
        }
        return new PageAssignment(
                page,
                sprite.getX(),
                sprite.getY(),
                sprite.contents().width(),
                sprite.contents().height()
        );
    }

    private static String requireAdvisorText(String value, String description) {
        Objects.requireNonNull(value, description);
        if (value.isBlank()) throw new IllegalArgumentException(description + " must not be blank");
        return value;
    }
}
