package com.teenkung.packforge.paging.internal.mc26_3.render;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** One-shot, bounded development trace for semantic render owners. */
public final class RenderRouteTrace {

    private static final int MAX_SAMPLES = 8;
    private static final long TIMEOUT_NANOS = Duration.ofSeconds(10).toNanos();
    private static final AtomicReference<Window> ACTIVE = new AtomicReference<>();
    private static final ConcurrentLinkedQueue<String> SAMPLES = new ConcurrentLinkedQueue<>();

    private RenderRouteTrace() {
    }

    public static void arm(Target target) {
        SAMPLES.clear();
        ACTIVE.set(new Window(target, System.nanoTime() + TIMEOUT_NANOS, new AtomicInteger()));
    }

    public static void record(Target target, String evidence) {
        Window window = ACTIVE.get();
        if (window == null || window.target() != target) {
            return;
        }
        if (System.nanoTime() > window.deadlineNanos()
                || window.count().getAndIncrement() >= MAX_SAMPLES) {
            ACTIVE.compareAndSet(window, null);
            return;
        }
        SAMPLES.add(evidence);
        if (window.count().get() >= MAX_SAMPLES) {
            ACTIVE.compareAndSet(window, null);
        }
    }

    public static Snapshot snapshot() {
        Window window = ACTIVE.get();
        boolean armed = window != null && System.nanoTime() <= window.deadlineNanos();
        if (!armed && window != null) {
            ACTIVE.compareAndSet(window, null);
        }
        return new Snapshot(armed ? window.target() : null, armed, List.copyOf(SAMPLES));
    }

    public static Target parse(String value) {
        return Target.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    public enum Target {
        ITEM_FRAME,
        BLOCK_DISPLAY,
        SPRITE_ID
    }

    public record Snapshot(Target target, boolean armed, List<String> samples) {
    }

    private record Window(Target target, long deadlineNanos, AtomicInteger count) {
    }
}
