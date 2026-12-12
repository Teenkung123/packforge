package com.teenkung.packforge.paging.internal.core.packing;

import java.util.Comparator;

/**
 * Stable quality comparison required by the plan.
 */
public final class PackingScorer implements Comparator<PackingResult> {

    @Override
    public int compare(PackingResult left, PackingResult right) {
        if (left.successful() != right.successful()) {
            return left.successful() ? -1 : 1;
        }
        if (!left.successful()) {
            return left.attemptId().compareTo(right.attemptId());
        }
        int pages = Integer.compare(left.pageCount(), right.pageCount());
        if (pages != 0) {
            return pages;
        }
        int area = Long.compare(left.allocatedTexelArea(), right.allocatedTexelArea());
        if (area != 0) {
            return area;
        }
        int dimension = Integer.compare(left.maximumPageDimension(), right.maximumPageDimension());
        return dimension != 0 ? dimension : left.attemptId().compareTo(right.attemptId());
    }
}
