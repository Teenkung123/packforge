package com.teenkung.packforge.paging.internal.core.packing;

import com.teenkung.packforge.paging.internal.api.ResourceKey;
import com.teenkung.packforge.paging.internal.core.packing.PackingAttempt.Heuristic;
import com.teenkung.packforge.paging.internal.core.packing.PackingAttempt.SortOrder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic, non-rotating MaxRects implementation with page-zero pins and
 * transactional coherent groups.
 */
public final class MaxRectsPacker {

    private static final int LARGE_INPUT_THRESHOLD = 2_048;
    private static final List<SortOrder> SORT_ORDERS = List.of(SortOrder.values());
    private static final List<Heuristic> HEURISTICS = List.of(Heuristic.values());

    public PackingResult pack(Collection<RectangleSpec> rectangles, Options options) {
        Objects.requireNonNull(rectangles, "rectangles");
        Objects.requireNonNull(options, "options");
        List<RectangleSpec> input = List.copyOf(rectangles);
        validateInput(input, options);
        if (input.isEmpty()) {
            int width = options.pageShape() == AtlasPageShape.UNIFORM_SQUARE
                    ? options.pageWidth() : options.alignment();
            int height = options.pageShape() == AtlasPageShape.UNIFORM_SQUARE
                    ? options.pageHeight() : options.alignment();
            return PackingResult.success(List.of(new PageLayout(0, width, height, List.of())), "empty");
        }
        if (input.size() >= LARGE_INPUT_THRESHOLD) {
            PackingResult byArea = packLarge(input, options, SortOrder.AREA);
            if (input.size() > 8192 || options.pageShape() != AtlasPageShape.UNIFORM_SQUARE) return byArea;
            PackingResult byHeight = packLarge(input, options, SortOrder.HEIGHT);
            return new PackingScorer().compare(byHeight, byArea) < 0 ? byHeight : byArea;
        }

        PackingScorer scorer = new PackingScorer();
        PackingResult best = null;
        int combinationCount = SORT_ORDERS.size() * HEURISTICS.size();
        int attempts = Math.min(options.packingAttempts(), combinationCount);
        for (int index = 0; index < attempts; index++) {
            SortOrder sortOrder = SORT_ORDERS.get(index % SORT_ORDERS.size());
            Heuristic heuristic = HEURISTICS.get((index / SORT_ORDERS.size()) % HEURISTICS.size());
            String attemptId = sortOrder.name().toLowerCase() + '-' + heuristic.name().toLowerCase();
            PackingResult candidate = packOnce(input, options, sortOrder, heuristic, attemptId);
            if (best == null || scorer.compare(candidate, best) < 0) {
                best = candidate;
            }
        }
        return Objects.requireNonNull(best);
    }

    /**
     * MaxRects' containment pruning is intentionally exhaustive and can become
     * pathological for resource packs containing many thousands of sprites.
     * Large families use deterministic first-fit decreasing shelves instead.
     * The shelf layout trades some density for bounded, predictable reload time.
     */
    private static PackingResult packLarge(
            List<RectangleSpec> input,
            Options options, SortOrder order
    ) {
        List<Unit> units = createUnits(input);
        units.sort(unitComparator(order));
        List<ShelfBin> bins = new ArrayList<>();
        int usableWidth = options.requirePowerOfTwoDimensions()
                ? Integer.highestOneBit(options.pageWidth()) : options.pageWidth();
        int usableHeight = options.requirePowerOfTwoDimensions()
                ? Integer.highestOneBit(options.pageHeight()) : options.pageHeight();
        bins.add(new ShelfBin(usableWidth, usableHeight, 0, 0));

        for (Unit unit : units) {
            if (unit.pinned()) {
                if (!bins.getFirst().placeAtomically(unit.members())) {
                    return PackingResult.failure(
                            "Pinned rectangle or coherent group does not fit page 0: " + unit.id(),
                            "large-shelf"
                    );
                }
                continue;
            }
            boolean placed = false;
            for (ShelfBin bin : bins) {
                if (bin.placeAtomically(unit.members())) {
                    placed = true;
                    break;
                }
            }
            if (placed) {
                continue;
            }
            if (bins.size() >= options.maxPages()) {
                return PackingResult.failure(
                        "Page limit " + options.maxPages() + " exceeded while placing " + unit.id(),
                        "large-shelf"
                );
            }
            ShelfBin next = new ShelfBin(
                    usableWidth,
                    usableHeight,
                    options.perOverflowPageReservationWidth(),
                    options.perOverflowPageReservationHeight()
            );
            if (!next.placeAtomically(unit.members())) {
                return PackingResult.failure(
                        "Rectangle or coherent group cannot fit one page: " + unit.id(),
                        "large-shelf"
                );
            }
            bins.add(next);
        }

        List<PageLayout> pages = new ArrayList<>(bins.size());
        for (int pageIndex = 0; pageIndex < bins.size(); pageIndex++) {
            ShelfBin bin = bins.get(pageIndex);
            int width = finalizedDimension(bin.usedWidth(), options.pageWidth(), options);
            int height = finalizedDimension(bin.usedHeight(), options.pageHeight(), options);
            List<Placement> placements = new ArrayList<>(bin.placements().size());
            for (RawPlacement raw : bin.placements()) {
                RectangleSpec spec = raw.spec();
                placements.add(new Placement(
                        spec.id(), pageIndex, raw.x(), raw.y(),
                        spec.slotWidth(), spec.slotHeight(), spec.width(), spec.height(),
                        spec.padding(), spec.alignment()
                ));
            }
            pages.add(new PageLayout(pageIndex, width, height, placements));
        }
        return PackingResult.success(pages, "large-shelf");
    }

    private static PackingResult packOnce(
            List<RectangleSpec> input,
            Options options,
            SortOrder sortOrder,
            Heuristic heuristic,
            String attemptId
    ) {
        List<Unit> units = createUnits(input);
        units.sort(unitComparator(sortOrder));
        List<Bin> bins = new ArrayList<>();
        int usableWidth = options.requirePowerOfTwoDimensions()
                ? Integer.highestOneBit(options.pageWidth()) : options.pageWidth();
        int usableHeight = options.requirePowerOfTwoDimensions()
                ? Integer.highestOneBit(options.pageHeight()) : options.pageHeight();
        bins.add(new Bin(usableWidth, usableHeight, 0, 0));

        for (Unit unit : units) {
            if (unit.pinned()) {
                if (!bins.getFirst().placeAtomically(unit.members(), heuristic)) {
                    return PackingResult.failure("Pinned rectangle or coherent group does not fit page 0: "
                            + unit.id(), attemptId);
                }
                continue;
            }
            BinChoice bestChoice = null;
            for (int pageIndex = 0; pageIndex < bins.size(); pageIndex++) {
                Bin candidate = bins.get(pageIndex).copy();
                if (candidate.placeAtomically(unit.members(), heuristic)) {
                    BinChoice choice = new BinChoice(pageIndex, candidate);
                    if (bestChoice == null || choice.compareTo(bestChoice) < 0) {
                        bestChoice = choice;
                    }
                }
            }
            if (bestChoice != null) {
                bins.set(bestChoice.pageIndex(), bestChoice.bin());
                continue;
            }
            if (bins.size() >= options.maxPages()) {
                return PackingResult.failure("Page limit " + options.maxPages()
                        + " exceeded while placing " + unit.id(), attemptId);
            }
            Bin next = new Bin(
                    usableWidth,
                    usableHeight,
                    options.perOverflowPageReservationWidth(),
                    options.perOverflowPageReservationHeight()
            );
            if (!next.placeAtomically(unit.members(), heuristic)) {
                return PackingResult.failure("Rectangle or coherent group cannot fit one page: "
                        + unit.id(), attemptId);
            }
            bins.add(next);
        }

        List<PageLayout> pages = new ArrayList<>(bins.size());
        for (int pageIndex = 0; pageIndex < bins.size(); pageIndex++) {
            Bin bin = bins.get(pageIndex);
            int width = finalizedDimension(bin.usedWidth(), options.pageWidth(), options);
            int height = finalizedDimension(bin.usedHeight(), options.pageHeight(), options);
            List<Placement> placements = new ArrayList<>(bin.placements().size());
            for (RawPlacement raw : bin.placements()) {
                RectangleSpec spec = raw.spec();
                placements.add(new Placement(spec.id(), pageIndex, raw.x(), raw.y(),
                        spec.slotWidth(), spec.slotHeight(), spec.width(), spec.height(),
                        spec.padding(), spec.alignment()));
            }
            pages.add(new PageLayout(pageIndex, width, height, placements));
        }
        return PackingResult.success(pages, attemptId);
    }

    private static List<Unit> createUnits(List<RectangleSpec> input) {
        Map<String, List<RectangleSpec>> coherent = new LinkedHashMap<>();
        List<Unit> units = new ArrayList<>();
        for (RectangleSpec spec : input) {
            if (spec.coherenceGroup() == null) {
                units.add(new Unit(spec.id().toString(), List.of(spec)));
            } else {
                coherent.computeIfAbsent(spec.coherenceGroup(), ignored -> new ArrayList<>()).add(spec);
            }
        }
        coherent.forEach((group, members) -> units.add(new Unit(group, List.copyOf(members))));
        return units;
    }

    private static Comparator<Unit> unitComparator(SortOrder order) {
        Comparator<Unit> comparator = switch (order) {
            case MAX_SIDE -> Comparator.comparingInt(Unit::maxSide).reversed()
                    .thenComparing(Comparator.comparingLong(Unit::area).reversed());
            case AREA -> Comparator.comparingLong(Unit::area).reversed()
                    .thenComparing(Comparator.comparingInt(Unit::maxSide).reversed());
            case HEIGHT -> Comparator.comparingInt(Unit::height).reversed()
                    .thenComparing(Comparator.comparingInt(Unit::width).reversed());
            case WIDTH -> Comparator.comparingInt(Unit::width).reversed()
                    .thenComparing(Comparator.comparingInt(Unit::height).reversed());
            case PINNED_GROUP_AREA -> Comparator.comparing(Unit::pinned).reversed()
                    .thenComparing(Unit::id)
                    .thenComparing(Comparator.comparingLong(Unit::area).reversed());
        };
        return Comparator.comparing(Unit::pinned).reversed()
                .thenComparing(comparator)
                .thenComparing(Unit::id);
    }

    private static void validateInput(List<RectangleSpec> input, Options options) {
        Set<ResourceKey> ids = new HashSet<>();
        for (RectangleSpec spec : input) {
            if (!ids.add(spec.id())) {
                throw new IllegalArgumentException("Duplicate rectangle ID: " + spec.id());
            }
            if (spec.alignment() != options.alignment()) {
                throw new IllegalArgumentException("All rectangles must use the configured family alignment");
            }
            if (spec.slotWidth() > options.pageWidth() || spec.slotHeight() > options.pageHeight()) {
                // Reported as a normal failed packing result by packOnce.
                continue;
            }
        }
    }

    private static int trimmedDimension(int used, int alignment, boolean powerOfTwo) {
        int aligned = Math.max(alignment, RectangleSpec.ceilToMultiple(used, alignment));
        if (!powerOfTwo) {
            return aligned;
        }
        int highest = Integer.highestOneBit(aligned);
        return aligned == highest ? aligned : Math.multiplyExact(highest, 2);
    }

    private static int finalizedDimension(int used, int configured, Options options) {
        return options.pageShape() == AtlasPageShape.UNIFORM_SQUARE
                ? configured
                : trimmedDimension(used, options.alignment(), options.requirePowerOfTwoDimensions());
    }

    public record Options(
            int pageWidth,
            int pageHeight,
            int maxPages,
            int alignment,
            boolean requirePowerOfTwoDimensions,
            int packingAttempts,
            int perOverflowPageReservationWidth,
            int perOverflowPageReservationHeight,
            AtlasPageShape pageShape
    ) {
        public Options(
                int pageWidth,
                int pageHeight,
                int maxPages,
                int alignment,
                boolean requirePowerOfTwoDimensions,
                int packingAttempts
        ) {
            this(pageWidth, pageHeight, maxPages, alignment, requirePowerOfTwoDimensions,
                    packingAttempts, 0, 0, AtlasPageShape.TRIMMED_RECTANGULAR);
        }

        public Options(
                int pageWidth,
                int pageHeight,
                int maxPages,
                int alignment,
                boolean requirePowerOfTwoDimensions,
                int packingAttempts,
                AtlasPageShape pageShape
        ) {
            this(pageWidth, pageHeight, maxPages, alignment, requirePowerOfTwoDimensions,
                    packingAttempts, 0, 0, pageShape);
        }

        public Options(
                int pageWidth,
                int pageHeight,
                int maxPages,
                int alignment,
                boolean requirePowerOfTwoDimensions,
                int packingAttempts,
                int perOverflowPageReservationWidth,
                int perOverflowPageReservationHeight
        ) {
            this(pageWidth, pageHeight, maxPages, alignment, requirePowerOfTwoDimensions,
                    packingAttempts, perOverflowPageReservationWidth,
                    perOverflowPageReservationHeight, AtlasPageShape.TRIMMED_RECTANGULAR);
        }

        public Options {
            Objects.requireNonNull(pageShape, "pageShape");
            if (pageWidth <= 0 || pageHeight <= 0 || maxPages <= 0 || alignment <= 0
                    || packingAttempts <= 0 || perOverflowPageReservationWidth < 0
                    || perOverflowPageReservationHeight < 0
                    || perOverflowPageReservationWidth > pageWidth
                    || perOverflowPageReservationHeight > pageHeight) {
                throw new IllegalArgumentException("Packing options must be positive");
            }
            if (pageWidth % alignment != 0 || pageHeight % alignment != 0) {
                throw new IllegalArgumentException("Page dimensions must be alignment multiples");
            }
            if (pageShape == AtlasPageShape.UNIFORM_SQUARE
                    && (pageWidth != pageHeight || Integer.bitCount(pageWidth) != 1)) {
                throw new IllegalArgumentException("Uniform-square pages require one power-of-two edge");
            }
        }
    }

    private record Unit(String id, List<RectangleSpec> members) {
        private Unit {
            members = members.stream()
                    .sorted(Comparator.comparingLong(RectangleSpec::slotArea).reversed()
                            .thenComparing(RectangleSpec::id))
                    .toList();
        }

        private boolean pinned() {
            return members.stream().anyMatch(RectangleSpec::pinnedToPageZero);
        }

        private long area() {
            return members.stream().mapToLong(RectangleSpec::slotArea).sum();
        }

        private int maxSide() {
            return members.stream()
                    .mapToInt(spec -> Math.max(spec.slotWidth(), spec.slotHeight())).max().orElse(0);
        }

        private int width() {
            return members.stream().mapToInt(RectangleSpec::slotWidth).max().orElse(0);
        }

        private int height() {
            return members.stream().mapToInt(RectangleSpec::slotHeight).max().orElse(0);
        }
    }

    private record RawRect(int x, int y, int width, int height) {
        private int right() {
            return x + width;
        }

        private int bottom() {
            return y + height;
        }

        private boolean intersects(RawRect other) {
            return x < other.right() && right() > other.x
                    && y < other.bottom() && bottom() > other.y;
        }

        private boolean contains(RawRect other) {
            return x <= other.x && y <= other.y
                    && right() >= other.right() && bottom() >= other.bottom();
        }
    }

    private record RawPlacement(RectangleSpec spec, int x, int y) {
    }

    private static final class Bin {
        private final int width;
        private final int height;
        private final int reservedWidth;
        private final int reservedHeight;
        private List<RawRect> free;
        private List<RawPlacement> placements;

        private Bin(int width, int height, int reservedWidth, int reservedHeight) {
            this.width = width;
            this.height = height;
            this.reservedWidth = reservedWidth;
            this.reservedHeight = reservedHeight;
            this.free = new ArrayList<>(List.of(new RawRect(0, 0, width, height)));
            this.placements = new ArrayList<>();
            if (reservedWidth > 0 && reservedHeight > 0) {
                occupy(new RawRect(
                        width - reservedWidth,
                        height - reservedHeight,
                        reservedWidth,
                        reservedHeight
                ));
            }
        }

        private Bin copy() {
            Bin copy = new Bin(width, height, reservedWidth, reservedHeight);
            copy.free = new ArrayList<>(free);
            copy.placements = new ArrayList<>(placements);
            return copy;
        }

        private boolean placeAtomically(List<RectangleSpec> specs, Heuristic heuristic) {
            Bin transaction = copy();
            for (RectangleSpec spec : specs) {
                Candidate candidate = transaction.find(spec.slotWidth(), spec.slotHeight(), heuristic);
                if (candidate == null) {
                    return false;
                }
                transaction.place(spec, candidate.rectangle());
            }
            free = transaction.free;
            placements = transaction.placements;
            return true;
        }

        private Candidate find(int rectangleWidth, int rectangleHeight, Heuristic heuristic) {
            Candidate best = null;
            for (RawRect available : free) {
                if (rectangleWidth > available.width || rectangleHeight > available.height) {
                    continue;
                }
                RawRect placed = new RawRect(available.x, available.y, rectangleWidth, rectangleHeight);
                int leftoverHorizontal = available.width - rectangleWidth;
                int leftoverVertical = available.height - rectangleHeight;
                long areaFit = (long) available.width * available.height
                        - (long) rectangleWidth * rectangleHeight;
                Candidate candidate = new Candidate(placed,
                        Math.min(leftoverHorizontal, leftoverVertical),
                        Math.max(leftoverHorizontal, leftoverVertical), areaFit, heuristic);
                if (best == null || candidate.compareTo(best) < 0) {
                    best = candidate;
                }
            }
            return best;
        }

        private void place(RectangleSpec spec, RawRect used) {
            occupy(used);
            placements.add(new RawPlacement(spec, used.x(), used.y()));
        }

        private void occupy(RawRect used) {
            List<RawRect> split = new ArrayList<>();
            for (RawRect available : free) {
                if (!available.intersects(used)) {
                    split.add(available);
                    continue;
                }
                if (used.x > available.x) {
                    split.add(new RawRect(available.x, available.y,
                            used.x - available.x, available.height));
                }
                if (used.right() < available.right()) {
                    split.add(new RawRect(used.right(), available.y,
                            available.right() - used.right(), available.height));
                }
                if (used.y > available.y) {
                    split.add(new RawRect(available.x, available.y,
                            available.width, used.y - available.y));
                }
                if (used.bottom() < available.bottom()) {
                    split.add(new RawRect(available.x, used.bottom(),
                            available.width, available.bottom() - used.bottom()));
                }
            }
            free = prune(split);
        }

        private static List<RawRect> prune(List<RawRect> rectangles) {
            List<RawRect> nonEmpty = rectangles.stream()
                    .filter(rectangle -> rectangle.width > 0 && rectangle.height > 0)
                    .distinct()
                    .toList();
            List<RawRect> result = new ArrayList<>(nonEmpty.size());
            for (int index = 0; index < nonEmpty.size(); index++) {
                RawRect candidate = nonEmpty.get(index);
                boolean contained = false;
                for (int otherIndex = 0; otherIndex < nonEmpty.size(); otherIndex++) {
                    if (index != otherIndex && nonEmpty.get(otherIndex).contains(candidate)) {
                        contained = true;
                        break;
                    }
                }
                if (!contained) {
                    result.add(candidate);
                }
            }
            result.sort(Comparator.comparingInt(RawRect::y)
                    .thenComparingInt(RawRect::x)
                    .thenComparingInt(RawRect::width)
                    .thenComparingInt(RawRect::height));
            return result;
        }

        private int usedWidth() {
            int placed = placements.stream()
                    .mapToInt(placement -> placement.x + placement.spec.slotWidth()).max().orElse(0);
            return reservedWidth > 0 ? Math.max(placed, width) : placed;
        }

        private int usedHeight() {
            int placed = placements.stream()
                    .mapToInt(placement -> placement.y + placement.spec.slotHeight()).max().orElse(0);
            return reservedHeight > 0 ? Math.max(placed, height) : placed;
        }

        private List<RawPlacement> placements() {
            return placements;
        }
    }

    private static final class ShelfBin {
        private final int width;
        private final int height;
        private final int reservedWidth;
        private final int reservedHeight;
        private List<Shelf> shelves = new ArrayList<>();
        private List<RawPlacement> placements = new ArrayList<>();

        private ShelfBin(int width, int height, int reservedWidth, int reservedHeight) {
            this.width = width;
            this.height = height;
            this.reservedWidth = reservedWidth;
            this.reservedHeight = reservedHeight;
        }

        private boolean placeAtomically(List<RectangleSpec> specs) {
            if (specs.size() == 1) {
                return place(specs.getFirst());
            }
            List<Shelf> originalShelves = new ArrayList<>(shelves);
            int originalPlacementCount = placements.size();
            for (RectangleSpec spec : specs) {
                if (!place(spec)) {
                    shelves = originalShelves;
                    placements.subList(originalPlacementCount, placements.size()).clear();
                    return false;
                }
            }
            return true;
        }

        private boolean place(RectangleSpec spec) {
            int rectangleWidth = spec.slotWidth();
            int rectangleHeight = spec.slotHeight();
            int shelfIndex = -1;
            int bestHeightWaste = Integer.MAX_VALUE;
            int bestRemainingWidth = Integer.MAX_VALUE;
            for (int index = 0; index < shelves.size(); index++) {
                Shelf shelf = shelves.get(index);
                int availableWidth = availableWidthForShelf(shelf.y(), shelf.height());
                if (rectangleHeight > shelf.height()
                        || rectangleWidth > availableWidth - shelf.usedWidth()) {
                    continue;
                }
                int heightWaste = shelf.height() - rectangleHeight;
                int remainingWidth = availableWidth - shelf.usedWidth() - rectangleWidth;
                if (heightWaste < bestHeightWaste
                        || (heightWaste == bestHeightWaste
                        && remainingWidth < bestRemainingWidth)) {
                    shelfIndex = index;
                    bestHeightWaste = heightWaste;
                    bestRemainingWidth = remainingWidth;
                }
            }
            if (shelfIndex >= 0) {
                Shelf shelf = shelves.get(shelfIndex);
                placements.add(new RawPlacement(spec, shelf.usedWidth(), shelf.y()));
                shelves.set(shelfIndex, shelf.withUsedWidth(shelf.usedWidth() + rectangleWidth));
                return true;
            }

            int y = shelves.stream().mapToInt(Shelf::bottom).max().orElse(0);
            int availableWidth = availableWidthForShelf(y, rectangleHeight);
            if (rectangleWidth > availableWidth || y + rectangleHeight > height) {
                return false;
            }
            shelves.add(new Shelf(y, rectangleHeight, rectangleWidth));
            placements.add(new RawPlacement(spec, 0, y));
            return true;
        }

        private int availableWidthForShelf(int y, int shelfHeight) {
            if (reservedWidth > 0 && reservedHeight > 0
                    && y < height
                    && y + shelfHeight > height - reservedHeight) {
                return width - reservedWidth;
            }
            return width;
        }

        private int usedWidth() {
            if (reservedWidth > 0 && reservedHeight > 0) {
                return width;
            }
            return shelves.stream().mapToInt(Shelf::usedWidth).max().orElse(0);
        }

        private int usedHeight() {
            if (reservedWidth > 0 && reservedHeight > 0) {
                return height;
            }
            return shelves.stream().mapToInt(Shelf::bottom).max().orElse(0);
        }

        private List<RawPlacement> placements() {
            return placements;
        }
    }

    private record Shelf(int y, int height, int usedWidth) {
        private int bottom() {
            return y + height;
        }

        private Shelf withUsedWidth(int nextUsedWidth) {
            return new Shelf(y, height, nextUsedWidth);
        }
    }

    private record Candidate(
            RawRect rectangle,
            int shortSideFit,
            int longSideFit,
            long areaFit,
            Heuristic heuristic
    ) implements Comparable<Candidate> {
        @Override
        public int compareTo(Candidate other) {
            int primary;
            int secondary;
            switch (heuristic) {
                case BEST_SHORT_SIDE_FIT -> {
                    primary = Integer.compare(shortSideFit, other.shortSideFit);
                    secondary = Integer.compare(longSideFit, other.longSideFit);
                }
                case BEST_AREA_FIT -> {
                    primary = Long.compare(areaFit, other.areaFit);
                    secondary = Integer.compare(shortSideFit, other.shortSideFit);
                }
                case BOTTOM_LEFT -> {
                    primary = Integer.compare(rectangle.bottom(), other.rectangle.bottom());
                    secondary = Integer.compare(rectangle.x, other.rectangle.x);
                }
                default -> throw new IllegalStateException("Unexpected heuristic: " + heuristic);
            }
            if (primary != 0) {
                return primary;
            }
            if (secondary != 0) {
                return secondary;
            }
            int y = Integer.compare(rectangle.y, other.rectangle.y);
            return y != 0 ? y : Integer.compare(rectangle.x, other.rectangle.x);
        }
    }

    private record BinChoice(int pageIndex, Bin bin) implements Comparable<BinChoice> {
        @Override
        public int compareTo(BinChoice other) {
            long area = (long) bin.usedWidth() * bin.usedHeight();
            long otherArea = (long) other.bin.usedWidth() * other.bin.usedHeight();
            int areaComparison = Long.compare(area, otherArea);
            return areaComparison != 0 ? areaComparison : Integer.compare(pageIndex, other.pageIndex);
        }
    }
}
