package com.teenkung.packforge.paging.internal.core.policy;

/**
 * Deterministic page-count growth for a fixed-quality atlas packing attempt.
 * This type deliberately has no knowledge of sprites or quality fallback.
 */
public final class AdaptivePageAllowance {

    private final int ceiling;
    private int current;

    public AdaptivePageAllowance(int initial, int ceiling) {
        if (initial <= 0 || ceiling <= 0 || initial > ceiling) {
            throw new IllegalArgumentException("Invalid page allowance bounds");
        }
        this.current = initial;
        this.ceiling = ceiling;
    }

    public int current() {
        return current;
    }

    public boolean canGrow() {
        return current < ceiling;
    }

    /**
     * Grows geometrically, with a minimum single-page increment near the lower
     * bound. This avoids a repack for every individual sprite.
     */
    public int grow() {
        if (!canGrow()) {
            return current;
        }
        int increment = Math.max(1, current / 2);
        long next = (long) current + increment;
        current = (int) Math.min(ceiling, next);
        return current;
    }

    public static int ceilDivide(long numerator, long denominator) {
        if (numerator < 0 || denominator <= 0) {
            throw new IllegalArgumentException("Invalid division operands");
        }
        long quotient = numerator / denominator;
        return Math.toIntExact(numerator % denominator == 0 ? quotient : Math.addExact(quotient, 1L));
    }
}
