package com.teenkung.packforge.paging.internal.mc26_3.compat.iris;

import java.util.concurrent.atomic.AtomicLong;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumRebuildCoordinator;

public final class IrisCompatDiagnostics {

    private static final AtomicLong SEMANTIC_UNWRAPS = new AtomicLong();
    private static volatile boolean registered;
    private static volatile long stagedGeneration;
    private static volatile int stagedPhysicalPageCount = 1;
    private static volatile long activeGeneration;
    private static volatile int activePhysicalPageCount = 1;
    private static volatile String activationStatus = "IDLE";

    private IrisCompatDiagnostics() {
    }

    public static void recordRegistered() {
        registered = true;
    }

    public static void recordSemanticUnwrap() {
        SEMANTIC_UNWRAPS.incrementAndGet();
    }

    public static void stagePhysicalPages(long generation, int pageCount) {
        if (generation < 0 || pageCount < 1) {
            throw new IllegalArgumentException("Iris physical page stage must be non-empty and generation-qualified");
        }
        stagedGeneration = generation;
        stagedPhysicalPageCount = pageCount;
        activationStatus = "STAGED";
    }

    /** Retained source compatibility for callers that already completed activation. */
    public static void recordPhysicalPages(long generation, int pageCount) {
        stagePhysicalPages(generation, pageCount);
        activeGeneration = generation;
        activePhysicalPageCount = pageCount;
        activationStatus = "ACTIVE";
    }

    public static void synchronizeActivation(SodiumRebuildCoordinator.Snapshot sodium) {
        if (sodium.status() == SodiumRebuildCoordinator.ActivationStatus.IDLE) {
            return;
        }
        activationStatus = sodium.status().name();
        if (sodium.status() == SodiumRebuildCoordinator.ActivationStatus.ACTIVE
            && stagedGeneration == sodium.activeGeneration()) {
            activeGeneration = stagedGeneration;
            activePhysicalPageCount = stagedPhysicalPageCount;
        }
    }

    public static Snapshot snapshot() {
        return new Snapshot(
            registered,
            activeGeneration,
            activePhysicalPageCount,
            SEMANTIC_UNWRAPS.get(),
            "Iris owns PBR companions for each uploaded physical TextureAtlas",
            stagedGeneration,
            stagedPhysicalPageCount,
            activationStatus
        );
    }

    public record Snapshot(
        boolean registered,
        long generation,
        int physicalPageCount,
        long semanticUnwraps,
        String pbrOwnership,
        long stagedGeneration,
        int stagedPhysicalPageCount,
        String activationStatus
    ) {
    }
}
