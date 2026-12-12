package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import java.util.Objects;

/**
 * Serializes page-pass activation with Sodium's render lifecycle. A resource
 * reload may stage pages from a worker thread, but only {@code setupTerrain}
 * may consume the request and enter Sodium's device-managed reload path.
 */
public final class SodiumRebuildCoordinator {

    private PendingActivation staged;
    private PendingActivation pending;
    private long executingGeneration = -1;
    private long activeGeneration;
    private ActivationStatus status = ActivationStatus.IDLE;
    private String lastFailure = "";

    public synchronized void stage(long generation, SodiumPagePassRegistry registry) {
        Objects.requireNonNull(registry, "registry");
        if (registry.generation() != generation) {
            throw new IllegalArgumentException("Staged Sodium generation does not match its registry");
        }
        if (generation <= currentKnownGeneration()) {
            throw new IllegalArgumentException("Sodium generation must increase before staging: " + generation);
        }
        staged = new PendingActivation(generation, registry);
        status = ActivationStatus.STAGED;
        lastFailure = "";
    }

    public synchronized SodiumPagePassRegistry requestActivation(long generation) {
        if (staged == null || staged.generation() != generation) {
            throw new IllegalStateException("No matching staged Sodium page set for generation " + generation);
        }
        if (pending != null) {
            if (pending.generation() == generation) {
                return pending.registry();
            }
            throw new IllegalStateException("Another Sodium activation is pending: " + pending.generation());
        }
        pending = staged;
        staged = null;
        status = ActivationStatus.WAITING_FOR_MANAGED_RELOAD;
        return pending.registry();
    }

    public synchronized boolean beginManagedReload(long generation) {
        if (pending == null || pending.generation() != generation) {
            SodiumCompatDiagnostics.recordStaleOutput();
            return false;
        }
        if (executingGeneration != -1) {
            return false;
        }
        executingGeneration = generation;
        status = ActivationStatus.RELOADING;
        SodiumCompatDiagnostics.recordRebuildRequest();
        return true;
    }

    public synchronized void onReloadHead() {
        if (executingGeneration != -1) {
            status = ActivationStatus.RELOADING;
        }
    }

    public synchronized boolean onReloadReturn(long generation) {
        if (executingGeneration != generation || pending == null || pending.generation() != generation) {
            SodiumCompatDiagnostics.recordStaleOutput();
            return false;
        }
        executingGeneration = -1;
        pending = null;
        activeGeneration = generation;
        status = ActivationStatus.ACTIVE;
        lastFailure = "";
        return true;
    }

    /**
     * No terrain buffers or build outputs exist at the title screen, so the
     * staged registry can become active without a device-managed reload.
     */
    public synchronized boolean activateWithoutWorld(long generation) {
        if (executingGeneration != -1
                || pending == null
                || pending.generation() != generation) {
            return false;
        }
        pending = null;
        activeGeneration = generation;
        status = ActivationStatus.ACTIVE;
        lastFailure = "";
        return true;
    }

    public synchronized void onReloadFailure(long generation, RuntimeException failure) {
        if (executingGeneration != generation) {
            return;
        }
        executingGeneration = -1;
        status = ActivationStatus.UNHEALTHY;
        lastFailure = failure.getClass().getSimpleName() + ": " + failure.getMessage();
        SodiumCompatDiagnostics.recordFailure("managed terrain rebuild", failure);
    }

    public synchronized void rollback(long generation, Throwable failure) {
        boolean matched = false;
        if (staged != null && staged.generation() == generation) {
            staged = null;
            matched = true;
        }
        if (pending != null && pending.generation() == generation) {
            pending = null;
            matched = true;
        }
        if (executingGeneration == generation) {
            executingGeneration = -1;
            matched = true;
        }
        if (matched) {
            status = ActivationStatus.UNHEALTHY;
            lastFailure = failure.getClass().getSimpleName() + ": " + failure.getMessage();
        }
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(
            status,
            staged == null ? -1 : staged.generation(),
            pending == null ? -1 : pending.generation(),
            executingGeneration,
            activeGeneration,
            lastFailure
        );
    }

    private long currentKnownGeneration() {
        long stagedGeneration = staged == null ? -1 : staged.generation();
        long pendingGeneration = pending == null ? -1 : pending.generation();
        return Math.max(stagedGeneration, pendingGeneration);
    }

    public enum ActivationStatus {
        IDLE,
        STAGED,
        WAITING_FOR_MANAGED_RELOAD,
        RELOADING,
        ACTIVE,
        UNHEALTHY
    }

    public record Snapshot(
        ActivationStatus status,
        long stagedGeneration,
        long pendingGeneration,
        long executingGeneration,
        long activeGeneration,
        String lastFailure
    ) {
    }

    private record PendingActivation(long generation, SodiumPagePassRegistry registry) {
    }
}
