package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.api.AtlasFamilyKey;
import com.teenkung.packforge.paging.internal.api.AtlasRenderRouteAdvisor;
import com.teenkung.packforge.paging.internal.api.FallbackResizeService;
import com.teenkung.packforge.paging.internal.api.RenderRouteDeclaration;
import com.teenkung.packforge.paging.internal.api.RenderRoutePolicy;
import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.api.TerrainSemanticAdvisor;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record AtlasIntegrationSnapshot(
        Map<AtlasFamilyKey, Set<ResourceKey>> pins,
        Map<AtlasFamilyKey, Map<ResourceKey, String>> coherenceGroups,
        List<FallbackResizeService> fallbackServices,
        List<TerrainSemanticAdvisor> terrainSemanticAdvisors,
        List<AtlasRenderRouteAdvisor> renderRouteAdvisors
) {
    public AtlasIntegrationSnapshot {
        pins = Map.copyOf(pins);
        coherenceGroups = Map.copyOf(coherenceGroups);
        fallbackServices = List.copyOf(fallbackServices);
        terrainSemanticAdvisors = List.copyOf(terrainSemanticAdvisors);
        renderRouteAdvisors = List.copyOf(renderRouteAdvisors);
    }

    public Set<ResourceKey> pins(AtlasFamily family) {
        return pins.getOrDefault(family.id(), Set.of());
    }

    public String coherenceGroup(AtlasFamily family, ResourceKey sprite) {
        return coherenceGroups.getOrDefault(family.id(), Map.of()).get(sprite);
    }

    public RouteAdvice routeAdvice(AtlasFamily family, ResourceKey sprite) {
        RouteAdvice selected = null;
        for (AtlasRenderRouteAdvisor advisor : renderRouteAdvisors) {
            RenderRouteDeclaration declaration;
            try {
                declaration = advisor.declarationFor(family.id(), sprite).orElse(null);
            } catch (RuntimeException failure) {
                throw new IllegalStateException(
                        "Render route advisor failed: " + advisor.advisorId(),
                        failure
                );
            }
            if (declaration == null) continue;
            if (declaration.policy() == RenderRoutePolicy.UNMANAGED) {
                throw new IllegalArgumentException(
                        "Render route advisor " + advisor.advisorId()
                                + " declared a sprite unmanaged inside managed family " + family.id()
                );
            }
            RouteAdvice next = new RouteAdvice(advisor.advisorId(), declaration);
            if (selected != null && !selected.declaration().equals(declaration)) {
                throw new IllegalArgumentException(
                        "Conflicting render route declarations for " + family.id() + "/" + sprite
                                + ": " + selected.advisorId() + " and " + advisor.advisorId()
                );
            }
            selected = next;
        }
        return selected;
    }

    public record RouteAdvice(String advisorId, RenderRouteDeclaration declaration) {
    }
}
