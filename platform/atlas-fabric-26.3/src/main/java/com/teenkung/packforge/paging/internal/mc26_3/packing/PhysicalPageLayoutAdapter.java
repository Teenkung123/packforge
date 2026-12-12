package com.teenkung.packforge.paging.internal.mc26_3.packing;

import com.teenkung.packforge.paging.internal.core.packing.PageLayout;

public final class PhysicalPageLayoutAdapter {

    private PhysicalPageLayoutAdapter() {
    }

    public static PhysicalPageLayout adapt(
            PageLayout layout,
            int pageIndex,
            int missingSlotWidth,
            int missingSlotHeight,
            int maximumPageEdge,
            boolean powerOfTwo
    ) {
        if (pageIndex == 0) {
            return new PhysicalPageLayout(layout, layout.width(), layout.height(), 0, 0, false);
        }
        if (layout.width() <= maximumPageEdge
                && layout.height() <= maximumPageEdge
                && missingSlotWidth <= layout.width()
                && missingSlotHeight <= layout.height()) {
            return new PhysicalPageLayout(
                    layout,
                    layout.width(),
                    layout.height(),
                    layout.width() - missingSlotWidth,
                    layout.height() - missingSlotHeight,
                    true
            );
        }
        throw new IllegalArgumentException(
                "Page " + pageIndex + " leaves no bounded space for its distinct missing sprite"
        );
    }

}
