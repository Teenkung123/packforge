package com.teenkung.packforge.paging.internal.api;

/** Policy an external render route declares for managed atlas sprites. */
public enum RenderRoutePolicy {
    /** The route reaches a standard page-aware submission boundary. */
    STANDARD_PAGE_AWARE,
    /** The declared route must keep its sprites on canonical page zero. */
    PIN_PAGE_ZERO,
    /** The provider supplies a version-specific rendering adapter. */
    CUSTOM_ADAPTER,
    /** The route deliberately remains outside Resource Pack Unbounded management. */
    UNMANAGED
}
