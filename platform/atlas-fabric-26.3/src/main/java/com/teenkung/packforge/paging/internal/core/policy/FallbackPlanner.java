package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.core.control.PlanningControl;
import com.teenkung.packforge.paging.internal.core.packing.AtlasPageShape;
import com.teenkung.packforge.paging.internal.core.packing.AtlasPageSizing;
import com.teenkung.packforge.paging.internal.core.packing.MaxRectsPacker;
import com.teenkung.packforge.paging.internal.core.packing.PackingScorer;
import com.teenkung.packforge.paging.internal.core.packing.PackingResult;
import com.teenkung.packforge.paging.internal.core.packing.RectangleSpec;
import com.teenkung.packforge.paging.internal.core.policy.ScaleDecision.SpritePriority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Executes the bounded quality ladder and deterministic selective-scale loop.
 */
public final class FallbackPlanner {

    private final MaxRectsPacker packer;
    private final MemoryEstimator memoryEstimator;

    public FallbackPlanner() {
        this(new MaxRectsPacker(), new MemoryEstimator());
    }

    public FallbackPlanner(MaxRectsPacker packer, MemoryEstimator memoryEstimator) {
        this.packer = Objects.requireNonNull(packer, "packer");
        this.memoryEstimator = Objects.requireNonNull(memoryEstimator, "memoryEstimator");
    }

    public Plan plan(
            Collection<SpriteCandidate> sprites,
            PageBudget budget,
            Settings settings
    ) {
        return plan(sprites, budget, settings, PlanningControl.unlimited());
    }

    /**
     * Plans with cooperative cancellation. Each quality or scale state is tried
     * against its bounded set of page-size candidates; it is never repacked for
     * each individual sprite decision.
     */
    public Plan plan(
            Collection<SpriteCandidate> sprites,
            PageBudget budget,
            Settings settings,
            PlanningControl control
    ) {
        Objects.requireNonNull(sprites, "sprites");
        Objects.requireNonNull(budget, "budget");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(control, "control");
        List<SpriteCandidate> candidates = sprites.stream()
                .sorted(Comparator.comparing(candidate -> candidate.rectangle().id()))
                .toList();
        validateCandidates(candidates);

        List<QualityProfile> profiles = QualityProfile.ladder(settings.requestedMipLevel(),
                settings.requestedAnisotropyBit(), settings.minimumMipLevel());
        int packCalls = 0;
        PackingResult lastResult = PackingResult.failure("No quality profile attempted", "none");
        for (int profileIndex = 0; profileIndex < profiles.size(); profileIndex++) {
            QualityProfile profile = profiles.get(profileIndex);
            control.checkDeadline();
            List<RectangleSpec> rectangles = atQuality(candidates, profile, Map.of(), control);
            PackAttempt attempt = pack(rectangles, budget, profile, control);
            lastResult = attempt.result();
            packCalls += attempt.calls();
            if (withinBudget(lastResult, budget, profile)) {
                return Plan.success(profile, lastResult, Map.of(), List.of(), profileIndex > 0,
                        metrics(control, packCalls, 0, 0));
            }
        }
        if (!settings.selectiveDownscaleEnabled()) {
            return Plan.failure(profiles.getLast(), lastResult,
                    "Selective downscale is disabled and no quality profile fits", metrics(control, packCalls, 0, 0));
        }

        QualityProfile fallbackProfile = profiles.getLast();
        List<ScaleUnit> units = scaleUnits(candidates, control);
        Map<ResourceKey, Integer> divisors = new LinkedHashMap<>();
        candidates.forEach(candidate -> divisors.put(candidate.rectangle().id(), 1));
        List<ScaleDecision> decisions = new ArrayList<>();
        Pressure pressure = pressure(candidates, fallbackProfile, budget, settings.occupancyPermille(), control);
        selectForPressure(units, divisors, decisions, fallbackProfile, settings.minimumSpriteEdge(), pressure, true, control);
        selectForPressure(units, divisors, decisions, fallbackProfile, settings.minimumSpriteEdge(), pressure, false, control);
        for (int round = 0; round <= settings.maxCorrectionRounds(); round++) {
            control.checkDeadline();
            PackAttempt attempt = pack(atQuality(candidates, fallbackProfile, divisors, control),
                    budget, fallbackProfile, control);
            lastResult = attempt.result();
            packCalls += attempt.calls();
            if (withinBudget(lastResult, budget, fallbackProfile)) {
                return Plan.success(fallbackProfile, lastResult, divisors, decisions, true,
                        metrics(control, packCalls, round, pressure.selectedSteps));
            }
            if (round == settings.maxCorrectionRounds() || !selectCorrection(units, divisors, decisions, fallbackProfile,
                    settings.minimumSpriteEdge(), pressure, control)) {
                return Plan.failure(fallbackProfile, lastResult,
                        "No eligible power-of-two scale decision can satisfy the configured bounds",
                        metrics(control, packCalls, round, pressure.selectedSteps));
            }
        }
        throw new AssertionError("unreachable");
    }

    public Optional<ScaleDecision> selectDecision(
            Collection<SpriteCandidate> candidates,
            Map<ResourceKey, Integer> currentDivisors,
            QualityProfile profile,
            int minimumSpriteEdge
    ) {
        Map<String, List<SpriteCandidate>> groups = new LinkedHashMap<>();
        for (SpriteCandidate candidate : candidates) {
            String group = candidate.rectangle().coherenceGroup();
            String key = group == null ? "\u0000" + candidate.rectangle().id() : group;
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(candidate);
        }
        return groups.values().stream()
                .map(group -> decisionForGroup(group, currentDivisors, profile, minimumSpriteEdge))
                .flatMap(Optional::stream)
                .min(ScaleDecision.PREFERRED_ORDER);
    }

    private Optional<ScaleDecision> decisionForGroup(
            List<SpriteCandidate> group,
            Map<ResourceKey, Integer> currentDivisors,
            QualityProfile profile,
            int minimumSpriteEdge
    ) {
        int divisor = group.stream()
                .mapToInt(candidate -> currentDivisors.getOrDefault(candidate.rectangle().id(), 1))
                .max().orElse(1);
        if (group.stream().anyMatch(candidate ->
                currentDivisors.getOrDefault(candidate.rectangle().id(), 1) != divisor)) {
            throw new IllegalArgumentException("Coherent group has inconsistent scale divisors");
        }
        if (group.stream().anyMatch(candidate -> candidate.priority() == SpritePriority.MISSING_TEXTURE)) {
            return Optional.empty();
        }
        int nextDivisor = Math.multiplyExact(divisor, 2);
        for (SpriteCandidate candidate : group) {
            RectangleSpec spec = candidate.rectangle();
            int nextWidth = spec.width() / nextDivisor;
            int nextHeight = spec.height() / nextDivisor;
            if (spec.width() % nextDivisor != 0 || spec.height() % nextDivisor != 0) {
                return Optional.empty();
            }
            boolean oversizedAtCurrentScale = spec.width() / divisor > candidate.hardwarePageEdge()
                    || spec.height() / divisor > candidate.hardwarePageEdge();
            if ((nextWidth < minimumSpriteEdge || nextHeight < minimumSpriteEdge)
                    && !oversizedAtCurrentScale) {
                return Optional.empty();
            }
            if (nextWidth < 1 || nextHeight < 1) {
                return Optional.empty();
            }
        }

        long currentArea = 0;
        long nextArea = 0;
        double penalty = 0;
        List<ResourceKey> ids = new ArrayList<>();
        SpritePriority hardest = SpritePriority.PARTICLE;
        for (SpriteCandidate candidate : group) {
            RectangleSpec base = candidate.rectangle().withQuality(profile.mipLevel(), profile.anisotropyBit());
            currentArea += base.scaledBy(divisor).slotArea();
            nextArea += base.scaledBy(nextDivisor).slotArea();
            double candidatePenalty = candidate.priority().weight()
                    * candidate.rectangle().visibleQualityWeight();
            penalty += candidatePenalty;
            if (candidate.priority().ordinal() < hardest.ordinal()) {
                hardest = candidate.priority();
            }
            ids.add(base.id());
        }
        long benefit = currentArea - nextArea;
        if (benefit <= 0 || !Double.isFinite(penalty)) {
            return Optional.empty();
        }
        double score = benefit / Math.max(penalty, 1.0e-9);
        return Optional.of(new ScaleDecision(ids, divisor, nextDivisor, benefit, penalty, score,
                hardest, group.size() == 1 ? "selective sprite scale" : "uniform coherent-group scale"));
    }

    private PackAttempt pack(
            List<RectangleSpec> rectangles,
            PageBudget budget,
            QualityProfile profile,
            PlanningControl control
    ) {
        int alignment = 1 << profile.mipLevel();
        if (budget.pageShape() == AtlasPageShape.UNIFORM_SQUARE && profile.mipLevel() > 0) {
            return packUniformSquares(rectangles, budget, profile, alignment, control);
        }
        control.consumeOperations(Math.max(1, rectangles.size()));
        return new PackAttempt(packer.pack(rectangles, new MaxRectsPacker.Options(
                        budget.maximumPageEdge(), budget.maximumPageEdge(), budget.maximumPages(),
                        alignment, budget.requirePowerOfTwoDimensions(), budget.packingAttempts(),
                        budget.perOverflowPageReservationWidth(),
                        budget.perOverflowPageReservationHeight())), 1);
    }

    private PackAttempt packUniformSquares(
            List<RectangleSpec> rectangles,
            PageBudget budget,
            QualityProfile profile,
            int alignment,
            PlanningControl control
    ) {
        control.consumeOperations(Math.max(1, rectangles.size()));
        List<Integer> edges = AtlasPageSizing.uniformSquareEdges(
                rectangles, budget.maximumPageEdge(), budget.maximumPages(), alignment,
                budget.perOverflowPageReservationWidth(),
                budget.perOverflowPageReservationHeight());
        if (edges.isEmpty()) {
            return new PackAttempt(PackingResult.failure(
                    "No power-of-two square page can satisfy the configured bounds",
                    "uniform-square-preflight"), 0);
        }
        PackingScorer scorer = new PackingScorer();
        PackingResult best = null;
        PackingResult bestOverBudget = null;
        PackingResult lastFailure = null;
        int attempts = 0;
        for (int edge : edges) {
            control.consumeOperations(Math.max(1, rectangles.size()));
            PackingResult candidate = packer.pack(rectangles, new MaxRectsPacker.Options(
                    edge, edge, budget.maximumPages(), alignment, true, budget.packingAttempts(),
                    budget.perOverflowPageReservationWidth(),
                    budget.perOverflowPageReservationHeight(), AtlasPageShape.UNIFORM_SQUARE));
            attempts++;
            if (!candidate.successful()) {
                lastFailure = candidate;
                continue;
            }
            if (memoryEstimator.estimateBytes(candidate.pages(), profile.mipLevel())
                    > budget.globalAtlasMemoryBudgetBytes()) {
                if (bestOverBudget == null || scorer.compare(candidate, bestOverBudget) < 0) {
                    bestOverBudget = candidate;
                }
                continue;
            }
            if (best == null || scorer.compare(candidate, best) < 0) {
                best = candidate;
            }
            if (candidate.pageCount() == 1) {
                break;
            }
        }
        if (best != null) {
            return new PackAttempt(best, attempts);
        }
        if (bestOverBudget != null) {
            return new PackAttempt(bestOverBudget, attempts);
        }
        PackingResult result = lastFailure == null
                ? PackingResult.failure("Uniform-square packing failed", "uniform-square")
                : lastFailure;
        return new PackAttempt(result, attempts);
    }

    private record PackAttempt(PackingResult result, int calls) {
    }

    private boolean withinBudget(
            PackingResult result,
            PageBudget budget,
            QualityProfile profile
    ) {
        return result.successful()
                && memoryEstimator.estimateBytes(result.pages(), profile.mipLevel())
                <= budget.globalAtlasMemoryBudgetBytes();
    }

    private static PlannerMetrics metrics(PlanningControl control, int calls, int rounds, int steps) {
        return new PlannerMetrics(control.elapsedNanos(), calls, rounds, steps);
    }

    private static List<ScaleUnit> scaleUnits(List<SpriteCandidate> candidates, PlanningControl control) {
        Map<String, List<SpriteCandidate>> grouped = new LinkedHashMap<>();
        for (SpriteCandidate candidate : candidates) {
            control.consumeOperations(1);
            String group = candidate.rectangle().coherenceGroup();
            grouped.computeIfAbsent(group == null ? "\u0000" + candidate.rectangle().id() : group,
                    ignored -> new ArrayList<>()).add(candidate);
        }
        return grouped.entrySet().stream().map(entry -> {
            List<SpriteCandidate> group = entry.getValue();
            SpritePriority priority = group.stream().map(SpriteCandidate::priority)
                    .min(Comparator.comparingInt(SpritePriority::ordinal)).orElseThrow();
            boolean pinned = group.stream().anyMatch(candidate -> candidate.rectangle().pinnedToPageZero());
            return new ScaleUnit(entry.getKey(), group, pinned, priority);
        }).toList();
    }

    private Pressure pressure(List<SpriteCandidate> candidates, QualityProfile profile, PageBudget budget,
                              int occupancyPermille, PlanningControl control) {
        long total = 0;
        long pinned = 0;
        Set<String> pinnedGroups = new HashSet<>();
        for (SpriteCandidate candidate : candidates) {
            control.consumeOperations(1);
            RectangleSpec rectangle = candidate.rectangle();
            if (rectangle.pinnedToPageZero() && rectangle.coherenceGroup() != null) {
                pinnedGroups.add(rectangle.coherenceGroup());
            }
        }
        for (SpriteCandidate candidate : candidates) {
            control.consumeOperations(1);
            long area = candidate.rectangle().withQuality(profile.mipLevel(), profile.anisotropyBit()).slotArea();
            total = Math.addExact(total, area);
            String group = candidate.rectangle().coherenceGroup();
            if (candidate.rectangle().pinnedToPageZero()
                    || (group != null && pinnedGroups.contains(group))) {
                pinned = Math.addExact(pinned, area);
            }
        }
        long edgeArea = (long) budget.maximumPageEdge() * budget.maximumPageEdge();
        long overflowArea = (long) (budget.maximumPageEdge() - budget.perOverflowPageReservationWidth())
                * (budget.maximumPageEdge() - budget.perOverflowPageReservationHeight());
        long pageCapacity = Math.addExact(edgeArea, Math.multiplyExact(overflowArea, budget.maximumPages() - 1L));
        long memoryCapacity = Math.multiplyExact(budget.globalAtlasMemoryBudgetBytes()
                / memoryEstimator.estimatePageBytes(budget.maximumPageEdge(), budget.maximumPageEdge(), profile.mipLevel()), edgeArea);
        long target = Math.max(1, Math.min(pageCapacity, memoryCapacity) * occupancyPermille / 1000);
        return new Pressure(total, pinned, target, Math.max(1, edgeArea * occupancyPermille / 1000));
    }

    private void selectForPressure(List<ScaleUnit> units, Map<ResourceKey, Integer> divisors,
                                   List<ScaleDecision> decisions, QualityProfile profile, int minimumEdge,
                                   Pressure pressure, boolean pinnedOnly, PlanningControl control) {
        PriorityQueue<QueuedStep> queue = queue(units, divisors, profile, minimumEdge, pinnedOnly, control);
        while ((pinnedOnly ? pressure.pinnedArea : pressure.totalArea) > (pinnedOnly ? pressure.pinnedTarget : pressure.totalTarget)) {
            QueuedStep next = queue.poll();
            if (next == null) return;
            apply(next, divisors, decisions, pressure);
            decisionForGroup(next.unit.candidates(), divisors, profile, minimumEdge)
                    .ifPresent(successor -> queue.add(new QueuedStep(next.unit, successor)));
            control.consumeOperations(1);
        }
    }

    private boolean selectCorrection(List<ScaleUnit> units, Map<ResourceKey, Integer> divisors,
                                     List<ScaleDecision> decisions, QualityProfile profile, int minimumEdge,
                                     Pressure pressure, PlanningControl control) {
        PriorityQueue<QueuedStep> queue = queue(units, divisors, profile, minimumEdge, false, control);
        int count = Math.max(1, (queue.size() + 3) / 4);
        for (int index = 0; index < count; index++) {
            QueuedStep next = queue.poll();
            if (next == null) return index > 0;
            apply(next, divisors, decisions, pressure);
            decisionForGroup(next.unit.candidates(), divisors, profile, minimumEdge)
                    .ifPresent(successor -> queue.add(new QueuedStep(next.unit, successor)));
            control.consumeOperations(1);
        }
        return true;
    }

    private PriorityQueue<QueuedStep> queue(List<ScaleUnit> units, Map<ResourceKey, Integer> divisors,
                                             QualityProfile profile, int minimumEdge, boolean pinnedOnly,
                                             PlanningControl control) {
        PriorityQueue<QueuedStep> queue = new PriorityQueue<>(Comparator.comparing(QueuedStep::decision,
                ScaleDecision.PREFERRED_ORDER));
        for (ScaleUnit unit : units) {
            control.consumeOperations(1);
            if (!pinnedOnly || unit.pinned()) {
                decisionForGroup(unit.candidates(), divisors, profile, minimumEdge)
                        .ifPresent(decision -> queue.add(new QueuedStep(unit, decision)));
            }
        }
        return queue;
    }

    private static void apply(QueuedStep step, Map<ResourceKey, Integer> divisors,
                              List<ScaleDecision> decisions, Pressure pressure) {
        ScaleDecision decision = step.decision();
        decision.sprites().forEach(sprite -> divisors.put(sprite, decision.toDivisor()));
        if (decisions.size() < 128) decisions.add(decision);
        if (pressure != null) {
            pressure.totalArea -= decision.texelBenefit();
            if (step.unit().pinned()) pressure.pinnedArea -= decision.texelBenefit();
            pressure.selectedSteps++;
        }
    }

    private record QueuedStep(ScaleUnit unit, ScaleDecision decision) { }

    private static final class Pressure {
        private long totalArea;
        private long pinnedArea;
        private final long totalTarget;
        private final long pinnedTarget;
        private int selectedSteps;
        private Pressure(long totalArea, long pinnedArea, long totalTarget, long pinnedTarget) {
            this.totalArea = totalArea; this.pinnedArea = pinnedArea;
            this.totalTarget = totalTarget; this.pinnedTarget = pinnedTarget;
        }
    }

    private static List<RectangleSpec> atQuality(
            List<SpriteCandidate> candidates,
            QualityProfile profile,
            Map<ResourceKey, Integer> divisors,
            PlanningControl control
    ) {
        List<RectangleSpec> rectangles = new ArrayList<>(candidates.size());
        for (SpriteCandidate candidate : candidates) {
            control.consumeOperations(1);
            rectangles.add(candidate.rectangle().withQuality(profile.mipLevel(), profile.anisotropyBit())
                    .scaledBy(divisors.getOrDefault(candidate.rectangle().id(), 1)));
        }
        return List.copyOf(rectangles);
    }

    private static void validateCandidates(List<SpriteCandidate> candidates) {
        Map<ResourceKey, SpriteCandidate> ids = new HashMap<>();
        for (SpriteCandidate candidate : candidates) {
            if (ids.put(candidate.rectangle().id(), candidate) != null) {
                throw new IllegalArgumentException("Duplicate sprite: " + candidate.rectangle().id());
            }
        }
    }

    public record Settings(
            int requestedMipLevel,
            int requestedAnisotropyBit,
            int minimumMipLevel,
            int minimumSpriteEdge,
            boolean selectiveDownscaleEnabled,
            int maxCorrectionRounds,
            int occupancyPermille
    ) {
        public Settings(int requestedMipLevel, int requestedAnisotropyBit, int minimumMipLevel,
                        int minimumSpriteEdge, boolean selectiveDownscaleEnabled) {
            this(requestedMipLevel, requestedAnisotropyBit, minimumMipLevel, minimumSpriteEdge,
                    selectiveDownscaleEnabled, 8, 920);
        }
        public Settings {
            if (requestedMipLevel < 0 || minimumMipLevel < 0
                    || minimumMipLevel > requestedMipLevel || requestedAnisotropyBit < 0
                    || minimumSpriteEdge <= 0 || maxCorrectionRounds < 0 || maxCorrectionRounds > 64
                    || occupancyPermille <= 0 || occupancyPermille > 1000) {
                throw new IllegalArgumentException("Invalid fallback settings");
            }
        }
    }

    public record SpriteCandidate(
            RectangleSpec rectangle,
            SpritePriority priority,
            int hardwarePageEdge
    ) {
        public SpriteCandidate {
            Objects.requireNonNull(rectangle, "rectangle");
            Objects.requireNonNull(priority, "priority");
            if (hardwarePageEdge <= 0) {
                throw new IllegalArgumentException("hardwarePageEdge must be positive");
            }
        }
    }

    public record Plan(
            boolean successful,
            QualityProfile qualityProfile,
            PackingResult packingResult,
            Map<ResourceKey, Integer> scaleDivisors,
            List<ScaleDecision> scaleDecisions,
            boolean fallbackApplied,
            String failureReason,
            PlannerMetrics metrics
    ) {
        public Plan {
            Objects.requireNonNull(qualityProfile, "qualityProfile");
            Objects.requireNonNull(packingResult, "packingResult");
            Objects.requireNonNull(metrics, "metrics");
            scaleDivisors = Map.copyOf(scaleDivisors);
            scaleDecisions = List.copyOf(scaleDecisions);
        }

        private static Plan success(
                QualityProfile profile,
                PackingResult result,
                Map<ResourceKey, Integer> divisors,
                List<ScaleDecision> decisions,
                boolean selectiveScale,
                PlannerMetrics metrics
        ) {
            return new Plan(true, profile, result, divisors, decisions,
                    selectiveScale, null, metrics);
        }

        private static Plan failure(QualityProfile profile, PackingResult result, String reason, PlannerMetrics metrics) {
            return new Plan(false, profile, result, Map.of(), List.of(), true,
                    Objects.requireNonNull(reason, "reason"), metrics);
        }
    }
}
