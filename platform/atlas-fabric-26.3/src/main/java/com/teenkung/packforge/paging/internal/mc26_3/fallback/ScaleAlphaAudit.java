package com.teenkung.packforge.paging.internal.mc26_3.fallback;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/** Bounded diagnostics for alpha semantics across selective sprite scaling. */
public final class ScaleAlphaAudit {

    private static final int MAX_SAMPLES = 128;
    private static final LongAdder SCALED = new LongAdder();
    private static final LongAdder OPAQUE = new LongAdder();
    private static final LongAdder CUTOUT = new LongAdder();
    private static final LongAdder TRANSLUCENT = new LongAdder();
    private static final LongAdder CLASS_MISMATCHES = new LongAdder();
    private static final ConcurrentLinkedQueue<Decision> DECISIONS = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger SAMPLE_COUNT = new AtomicInteger();
    private static volatile long generation = -1L;

    private ScaleAlphaAudit() {
    }

    public static void record(
            Identifier spriteId,
            int divisor,
            AlphaClass sourceClass,
            AlphaClass resultClass
    ) {
        SCALED.increment();
        switch (sourceClass) {
            case OPAQUE -> OPAQUE.increment();
            case CUTOUT -> CUTOUT.increment();
            case TRANSLUCENT -> TRANSLUCENT.increment();
        }
        if (sourceClass != resultClass) {
            CLASS_MISMATCHES.increment();
        }
        if (SAMPLE_COUNT.getAndIncrement() < MAX_SAMPLES) {
            DECISIONS.add(new Decision(spriteId.toString(), divisor, sourceClass.name(), resultClass.name()));
        }
    }

    public static Snapshot snapshot() {
        return new Snapshot(
                generation,
                SCALED.sum(),
                OPAQUE.sum(),
                CUTOUT.sum(),
                TRANSLUCENT.sum(),
                CLASS_MISMATCHES.sum(),
                List.copyOf(new ArrayList<>(DECISIONS))
        );
    }

    public static synchronized void clearForGeneration(long newGeneration) {
        SCALED.reset();
        OPAQUE.reset();
        CUTOUT.reset();
        TRANSLUCENT.reset();
        CLASS_MISMATCHES.reset();
        DECISIONS.clear();
        SAMPLE_COUNT.set(0);
        generation = newGeneration;
    }

    public record Decision(String spriteId, int divisor, String sourceAlphaClass, String resultAlphaClass) {
    }

    public record Snapshot(
            long generation,
            long scaledSpriteCount,
            long opaqueSourceCount,
            long cutoutSourceCount,
            long translucentSourceCount,
            long alphaClassMismatchCount,
            List<Decision> decisions
    ) {
    }
}
