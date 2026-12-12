package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.core.control.PlanningControl;
import com.teenkung.packforge.paging.internal.core.packing.AtlasPageShape;
import com.teenkung.packforge.paging.internal.core.packing.AtlasPageSizing;
import com.teenkung.packforge.paging.internal.core.packing.MaxRectsPacker;
import com.teenkung.packforge.paging.internal.core.packing.PackingScorer;
import com.teenkung.packforge.paging.internal.core.packing.PackingResult;
import com.teenkung.packforge.paging.internal.core.packing.RectangleSpec;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * Packs one already-selected quality profile without changing any source
 * dimensions, padding, mip level, or anisotropy selection.
 */
public final class LosslessAtlasPlanner {

    public static final int DEFAULT_INTERNAL_MAXIMUM_PAGES = 64;

    private final MaxRectsPacker packer;
    private final MemoryEstimator memoryEstimator;

    public LosslessAtlasPlanner() {
        this(new MaxRectsPacker(), new MemoryEstimator());
    }

    public LosslessAtlasPlanner(MaxRectsPacker packer, MemoryEstimator memoryEstimator) {
        this.packer = Objects.requireNonNull(packer, "packer");
        this.memoryEstimator = Objects.requireNonNull(memoryEstimator, "memoryEstimator");
    }

    public LosslessPlanningResult plan(Collection<RectangleSpec> rectangles, Settings settings) {
        return plan(rectangles, settings, PlanningControl.unlimited());
    }

    public LosslessPlanningResult plan(
            Collection<RectangleSpec> rectangles, Settings settings, PlanningControl control
    ) {
        Objects.requireNonNull(rectangles, "rectangles");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(control, "control");
        List<RectangleSpec> input = rectangles.stream()
                .sorted(Comparator.comparing(RectangleSpec::id))
                .toList();
        validateFixedQuality(input);
        if (settings.pageShape() == AtlasPageShape.UNIFORM_SQUARE) {
            return planUniformSquares(input, settings, control);
        }
        return planTrimmedRectangles(input, settings, control);
    }

    private LosslessPlanningResult planTrimmedRectangles(
            List<RectangleSpec> input, Settings settings, PlanningControl control
    ) {
        Facts facts = facts(input, settings.pageEdge(), control);
        int ceiling = effectiveCeiling(settings);
        int initial = Math.min(ceiling, Math.max(1, facts.lowerBoundPages()));

        if (facts.oversized() != null) {
            return failed(PackingResult.failure("Rectangle exceeds page edge: " + facts.oversized().id(), "preflight"),
                    LosslessFailureReason.Code.OVERSIZED_RECTANGLE, facts, initial, initial, ceiling, "preflight", 1);
        }
        if (facts.pinnedLowerBound() > 1) {
            return failed(PackingResult.failure("Pinned rectangles cannot fit page 0", "preflight"),
                    LosslessFailureReason.Code.PINNED_PAGE_ZERO, facts, facts.pinnedLowerBound(), initial,
                    ceiling, "preflight", 1);
        }

        AdaptivePageAllowance allowance = new AdaptivePageAllowance(initial, ceiling);
        PackingResult last = null;
        int attempts = 0;
        while (true) {
            control.consumeOperations(Math.max(1, input.size()));
            last = packer.pack(input, new MaxRectsPacker.Options(
                    settings.pageEdge(), settings.pageEdge(), allowance.current(), facts.alignment(),
                    settings.requirePowerOfTwoDimensions(), settings.packingAttempts(),
                    settings.overflowReservationWidth(), settings.overflowReservationHeight()));
            attempts++;
            if (last.successful()) {
                long bytes = memoryEstimator.estimateBytes(last.pages(), facts.mipLevel());
                if (settings.memoryBudget().explicitBytes().isPresent()
                        && bytes > settings.memoryBudget().explicitBytes().getAsLong()) {
                    return failed(last, LosslessFailureReason.Code.MEMORY_BUDGET, facts,
                            allowance.current(), allowance.current(), ceiling, last.attemptId(), attempts);
                }
                return LosslessPlanningResult.success(last, attempts, bytes);
            }
            if (!allowance.canGrow()) {
                LosslessFailureReason.Code code = ceilingReason(settings, facts, last);
                return failed(last, code, facts, allowance.current() + 1, allowance.current(), ceiling,
                        last.attemptId(), attempts);
            }
            allowance.grow();
        }
    }

    private LosslessPlanningResult planUniformSquares(
            List<RectangleSpec> input, Settings settings, PlanningControl control
    ) {
        int ceiling = effectiveCeiling(settings);
        int maximumSquareEdge = Integer.highestOneBit(settings.pageEdge());
        Facts facts = facts(input, maximumSquareEdge, control);
        int initial = Math.min(ceiling, Math.max(1, facts.lowerBoundPages()));
        if (facts.oversized() != null) {
            return failed(PackingResult.failure(
                            "Rectangle exceeds largest supported square page: " + facts.oversized().id(),
                            "uniform-square-preflight"),
                    LosslessFailureReason.Code.OVERSIZED_RECTANGLE, facts, initial, initial,
                    ceiling, "uniform-square-preflight", 1);
        }
        if (facts.pinnedLowerBound() > 1) {
            return failed(PackingResult.failure("Pinned rectangles cannot fit square page 0",
                            "uniform-square-preflight"),
                    LosslessFailureReason.Code.PINNED_PAGE_ZERO, facts, facts.pinnedLowerBound(),
                    initial, ceiling, "uniform-square-preflight", 1);
        }
        if (facts.largestGroupArea() > (long) maximumSquareEdge * maximumSquareEdge) {
            PackingResult result = PackingResult.failure(
                    "Coherent group cannot fit the largest supported square page: " + facts.largestGroup(),
                    "uniform-square-preflight");
            return failed(result, LosslessFailureReason.Code.COHERENT_GROUP, facts,
                    initial, initial, ceiling, result.attemptId(), 1);
        }

        control.consumeOperations(Math.max(1, input.size()));
        List<Integer> edges = AtlasPageSizing.uniformSquareEdges(
                input, settings.pageEdge(), ceiling, facts.alignment(),
                settings.overflowReservationWidth(), settings.overflowReservationHeight());
        if (edges.isEmpty()) {
            PackingResult result = PackingResult.failure(
                    "No power-of-two square page can satisfy the configured page ceiling",
                    "uniform-square-preflight");
            return failed(result, ceilingReason(settings, facts, result), facts,
                    Math.max(ceiling + 1, facts.lowerBoundPages()), ceiling, ceiling,
                    result.attemptId(), 1);
        }

        PackingScorer scorer = new PackingScorer();
        PackingResult best = null;
        long bestBytes = 0;
        PackingResult bestOverBudget = null;
        PackingResult lastFailure = null;
        int attempts = 0;
        for (int edge : edges) {
            control.consumeOperations(Math.max(1, input.size()));
            PackingResult candidate = packer.pack(input, new MaxRectsPacker.Options(
                    edge, edge, ceiling, facts.alignment(), true, settings.packingAttempts(),
                    settings.overflowReservationWidth(), settings.overflowReservationHeight(),
                    AtlasPageShape.UNIFORM_SQUARE));
            attempts++;
            if (!candidate.successful()) {
                lastFailure = candidate;
                continue;
            }
            long bytes = memoryEstimator.estimateBytes(candidate.pages(), facts.mipLevel());
            if (settings.memoryBudget().explicitBytes().isPresent()
                    && bytes > settings.memoryBudget().explicitBytes().getAsLong()) {
                if (bestOverBudget == null || scorer.compare(candidate, bestOverBudget) < 0) {
                    bestOverBudget = candidate;
                }
                continue;
            }
            if (best == null || scorer.compare(candidate, best) < 0) {
                best = candidate;
                bestBytes = bytes;
            }
            if (candidate.pageCount() == 1) {
                break;
            }
        }
        if (best != null) {
            return LosslessPlanningResult.success(best, attempts, bestBytes);
        }
        if (bestOverBudget != null) {
            return failed(bestOverBudget, LosslessFailureReason.Code.MEMORY_BUDGET, facts,
                    bestOverBudget.pageCount(), bestOverBudget.pageCount(), ceiling,
                    bestOverBudget.attemptId(), attempts);
        }
        PackingResult failure = lastFailure == null
                ? PackingResult.failure("Uniform-square packing failed", "uniform-square")
                : lastFailure;
        return failed(failure, ceilingReason(settings, facts, failure), facts,
                Math.max(ceiling + 1, facts.lowerBoundPages()), ceiling, ceiling,
                failure.attemptId(), Math.max(1, attempts));
    }

    private static int effectiveCeiling(Settings settings) {
        int ceiling = settings.explicitPageCeiling() == 0
                ? settings.internalMaximumPages() : settings.explicitPageCeiling();
        if (settings.backendPageCeiling() > 0) {
            ceiling = Math.min(ceiling, settings.backendPageCeiling());
        }
        return ceiling;
    }

    private static LosslessFailureReason.Code ceilingReason(Settings settings, Facts facts, PackingResult result) {
        if (result.failure().orElse("").contains("Pinned")) {
            return LosslessFailureReason.Code.PINNED_PAGE_ZERO;
        }
        if (result.failure().orElse("").contains("coherent group")) {
            return LosslessFailureReason.Code.COHERENT_GROUP;
        }
        if (settings.backendPageCeiling() > 0
                && settings.backendPageCeiling() <= settings.internalMaximumPages()
                && (settings.explicitPageCeiling() == 0
                || settings.backendPageCeiling() <= settings.explicitPageCeiling())) {
            return LosslessFailureReason.Code.BACKEND_CAPABILITY;
        }
        return LosslessFailureReason.Code.PAGE_LIMIT;
    }

    private static LosslessPlanningResult failed(
            PackingResult result, LosslessFailureReason.Code code, Facts facts, int requiredPages,
            int attemptedPages, int ceiling, String attemptId, int attempts
    ) {
        String message = result.failure().orElse("Lossless packing failed");
        LosslessFailureReason failure = new LosslessFailureReason(code, message, requiredPages, attemptedPages,
                ceiling, facts.largest().id(), facts.largest().slotWidth(), facts.largest().slotHeight(),
                facts.largestGroup(), facts.pinnedArea(), attemptId);
        return LosslessPlanningResult.failure(result, failure, attempts);
    }

    private static Facts facts(List<RectangleSpec> rectangles, int pageEdge, PlanningControl control) {
        if (rectangles.isEmpty()) {
            return new Facts(new RectangleSpec(ResourceKey.parse("minecraft:empty"), 1, 1, 0, 0), null,
                    0, 0, 1, 1, 0, 1, null, 0);
        }
        RectangleSpec largest = rectangles.stream().max(Comparator.comparingLong(RectangleSpec::slotArea)
                .thenComparing(RectangleSpec::id)).orElseThrow();
        RectangleSpec oversized = null;
        long totalArea = 0;
        long pinnedArea = 0;
        Map<String, GroupFacts> groups = new LinkedHashMap<>();
        for (RectangleSpec rectangle : rectangles) {
            control.consumeOperations(1);
            totalArea = Math.addExact(totalArea, rectangle.slotArea());
            if (rectangle.pinnedToPageZero() && rectangle.coherenceGroup() == null) {
                pinnedArea = Math.addExact(pinnedArea, rectangle.slotArea());
            }
            if (rectangle.slotWidth() > pageEdge || rectangle.slotHeight() > pageEdge) oversized = rectangle;
            if (rectangle.coherenceGroup() != null) {
                groups.compute(rectangle.coherenceGroup(), (ignored, group) -> group == null
                        ? new GroupFacts(rectangle.slotArea(), rectangle.pinnedToPageZero())
                        : new GroupFacts(Math.addExact(group.area(), rectangle.slotArea()),
                        group.pinned() || rectangle.pinnedToPageZero()));
            }
        }
        for (GroupFacts group : groups.values()) {
            if (group.pinned()) {
                pinnedArea = Math.addExact(pinnedArea, group.area());
            }
        }
        Map.Entry<String, GroupFacts> largestGroupEntry = groups.entrySet().stream()
                .max(Comparator.comparingLong(entry -> entry.getValue().area()))
                .orElse(null);
        String largestGroup = largestGroupEntry == null ? null : largestGroupEntry.getKey();
        long largestGroupArea = largestGroupEntry == null ? 0 : largestGroupEntry.getValue().area();
        int alignment = rectangles.getFirst().alignment();
        long pageArea = Math.multiplyExact((long) pageEdge, pageEdge);
        int lowerBound = AdaptivePageAllowance.ceilDivide(totalArea, pageArea);
        int pinnedLowerBound = AdaptivePageAllowance.ceilDivide(pinnedArea, pageArea);
        return new Facts(largest, oversized, totalArea, pinnedArea, lowerBound, pinnedLowerBound,
                rectangles.getFirst().mipLevel(), alignment, largestGroup, largestGroupArea);
    }

    private static void validateFixedQuality(List<RectangleSpec> rectangles) {
        if (rectangles.isEmpty()) return;
        int mip = rectangles.getFirst().mipLevel();
        int anisotropy = rectangles.getFirst().anisotropyBit();
        for (RectangleSpec rectangle : rectangles) {
            if (rectangle.mipLevel() != mip || rectangle.anisotropyBit() != anisotropy) {
                throw new IllegalArgumentException("Lossless planning requires one fixed quality profile");
            }
        }
    }

    private record Facts(
            RectangleSpec largest, RectangleSpec oversized, long totalArea, long pinnedArea,
            int lowerBoundPages, int pinnedLowerBound, int mipLevel, int alignment, String largestGroup,
            long largestGroupArea
    ) {
    }

    private record GroupFacts(long area, boolean pinned) {
    }

    public record Settings(
            int pageEdge,
            int explicitPageCeiling,
            int backendPageCeiling,
            OptionalMemoryBudget memoryBudget,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts,
            int internalMaximumPages,
            int overflowReservationWidth,
            int overflowReservationHeight,
            AtlasPageShape pageShape
    ) {
        public Settings(int pageEdge, int explicitPageCeiling, int backendPageCeiling,
                        OptionalLong memoryBudgetBytes, boolean requirePowerOfTwoDimensions, int packingAttempts) {
            this(pageEdge, explicitPageCeiling, backendPageCeiling, new OptionalMemoryBudget(memoryBudgetBytes),
                    requirePowerOfTwoDimensions, packingAttempts, DEFAULT_INTERNAL_MAXIMUM_PAGES, 0, 0,
                    AtlasPageShape.TRIMMED_RECTANGULAR);
        }

        public Settings(int pageEdge, int explicitPageCeiling, int backendPageCeiling,
                        OptionalLong memoryBudgetBytes, boolean requirePowerOfTwoDimensions, int packingAttempts,
                        AtlasPageShape pageShape) {
            this(pageEdge, explicitPageCeiling, backendPageCeiling, new OptionalMemoryBudget(memoryBudgetBytes),
                    requirePowerOfTwoDimensions, packingAttempts, DEFAULT_INTERNAL_MAXIMUM_PAGES, 0, 0,
                    pageShape);
        }

        public Settings(
                int pageEdge,
                int explicitPageCeiling,
                int backendPageCeiling,
                OptionalMemoryBudget memoryBudget,
                boolean requirePowerOfTwoDimensions,
                int packingAttempts,
                int internalMaximumPages,
                int overflowReservationWidth,
                int overflowReservationHeight
        ) {
            this(pageEdge, explicitPageCeiling, backendPageCeiling, memoryBudget,
                    requirePowerOfTwoDimensions, packingAttempts, internalMaximumPages,
                    overflowReservationWidth, overflowReservationHeight,
                    AtlasPageShape.TRIMMED_RECTANGULAR);
        }

        public Settings {
            Objects.requireNonNull(memoryBudget, "memoryBudget");
            Objects.requireNonNull(pageShape, "pageShape");
            if (pageEdge <= 0 || explicitPageCeiling < 0 || backendPageCeiling < 0
                    || packingAttempts <= 0 || internalMaximumPages < DEFAULT_INTERNAL_MAXIMUM_PAGES
                    || overflowReservationWidth < 0 || overflowReservationHeight < 0
                    || overflowReservationWidth > pageEdge || overflowReservationHeight > pageEdge) {
                throw new IllegalArgumentException("Invalid lossless planner settings");
            }
        }
    }
}
