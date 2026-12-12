package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Attempt-local, generation-qualified terrain route evidence. Callers normally
 * construct this only when an opt-in trace is requested; disabled instances are
 * intentionally no-ops.
 */
public final class TerrainRouteAudit {
    public static final int DEFAULT_MAX_EVENTS = 64;

    private final long generation;
    private final Set<String> tracedSprites;
    private final int maximumEvents;
    private final EnumMap<RouteStage, Long> stageCounts = new EnumMap<>(RouteStage.class);
    private final List<RouteEvent> events = new ArrayList<>();
    private long droppedEvents;

    private TerrainRouteAudit(long generation, Set<String> tracedSprites, int maximumEvents) {
        if (generation < 0) throw new IllegalArgumentException("generation must not be negative");
        if (maximumEvents < 1) throw new IllegalArgumentException("maximumEvents must be positive");
        this.generation = generation;
        this.tracedSprites = Set.copyOf(tracedSprites);
        this.maximumEvents = maximumEvents;
        for (RouteStage stage : RouteStage.values()) stageCounts.put(stage, 0L);
    }

    public static TerrainRouteAudit disabled(long generation) {
        return new TerrainRouteAudit(generation, Set.of(), DEFAULT_MAX_EVENTS);
    }

    public static TerrainRouteAudit tracing(long generation, Set<String> tracedSprites, int maximumEvents) {
        Objects.requireNonNull(tracedSprites, "tracedSprites");
        return new TerrainRouteAudit(generation, tracedSprites, maximumEvents);
    }

    public boolean enabled() {
        return !tracedSprites.isEmpty();
    }

    public void record(RouteStage stage, String spriteId, int pageIndex, String physicalTextureId,
                       String semanticPass, String detail) {
        if (!enabled()) return;
        Objects.requireNonNull(stage, "stage");
        Objects.requireNonNull(spriteId, "spriteId");
        if (!tracedSprites.contains(spriteId)) return;
        if (pageIndex < 0) throw new IllegalArgumentException("pageIndex must not be negative");
        synchronized (this) {
            stageCounts.compute(stage, (ignored, count) -> count + 1L);
            if (events.size() >= maximumEvents) {
                droppedEvents++;
                return;
            }
            events.add(new RouteEvent(stage, spriteId, pageIndex,
                    requireText(physicalTextureId, "physicalTextureId"),
                    requireText(semanticPass, "semanticPass"),
                    detail == null ? "" : detail));
        }
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(generation, enabled() ? SamplingStatus.SAMPLED : SamplingStatus.NOT_SAMPLED,
                Map.copyOf(stageCounts), List.copyOf(events), droppedEvents);
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }

    public Set<String> tracedSprites() {
        return tracedSprites;
    }

    public enum RouteStage {
        PLAN_ASSIGNED,
        MODEL_MATERIAL_BAKED,
        QUAD_EMITTED,
        TRANSLUCENT_COLLECTOR_ACCEPTED,
        BUILDER_SELECTED,
        MESH_CREATED,
        MESH_UPLOADED,
        RENDER_LIST_INCLUDED,
        PASS_DRAWN,
        SAMPLER_BOUND
    }

    public enum SamplingStatus { NOT_SAMPLED, SAMPLED }

    public record RouteEvent(RouteStage stage, String spriteId, int pageIndex, String physicalTextureId,
                             String semanticPass, String detail) {
    }

    public record Snapshot(long generation, SamplingStatus samplingStatus, java.util.Map<RouteStage, Long> stageCounts,
                           List<RouteEvent> events, long droppedEvents) {
        public Snapshot {
            stageCounts = java.util.Map.copyOf(stageCounts);
            events = List.copyOf(events);
        }
    }
}
