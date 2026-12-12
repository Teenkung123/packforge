package com.teenkung.packforge.paging.internal.core.lifecycle;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Atomic staged-to-committed lifecycle. Failure retires only staged state and
 * intentionally leaves the last good snapshot active.
 */
public final class CommitState<T> implements AutoCloseable {

    private final Consumer<T> releaser;
    private GenerationToken planningToken;
    private GenerationToken committedToken;
    private T staged;
    private T committed;
    private Phase phase = Phase.IDLE;
    private String lastFailure;

    public CommitState(Consumer<T> releaser) {
        this.releaser = Objects.requireNonNull(releaser, "releaser");
    }

    public synchronized void begin(GenerationToken token) {
        Objects.requireNonNull(token, "token");
        if (planningToken != null && token.generation() <= planningToken.generation()) {
            throw new IllegalArgumentException("Reload token is stale: " + token);
        }
        releaseStaged();
        planningToken = token;
        phase = Phase.PLANNING;
        lastFailure = null;
    }

    public synchronized void stage(GenerationToken token, T snapshot) {
        requireActive(token, Phase.PLANNING);
        staged = Objects.requireNonNull(snapshot, "snapshot");
        phase = Phase.STAGED;
    }

    public synchronized boolean commit(GenerationToken token) {
        if (!matches(token) || phase != Phase.STAGED) {
            return false;
        }
        T previous = committed;
        committed = staged;
        staged = null;
        committedToken = token;
        phase = Phase.COMMITTED;
        if (previous != null && previous != committed) {
            releaser.accept(previous);
        }
        return true;
    }

    public synchronized boolean fail(GenerationToken token, String reason) {
        Objects.requireNonNull(reason, "reason");
        if (!matches(token) || (phase != Phase.PLANNING && phase != Phase.STAGED)) {
            return false;
        }
        releaseStaged();
        phase = Phase.FAILED;
        lastFailure = reason;
        return true;
    }

    public synchronized boolean isCurrent(GenerationToken token) {
        return matches(token);
    }

    public synchronized Optional<T> committedSnapshot() {
        return Optional.ofNullable(committed);
    }

    public synchronized Optional<GenerationToken> committedToken() {
        return Optional.ofNullable(committedToken);
    }

    public synchronized Phase phase() {
        return phase;
    }

    public synchronized Optional<String> lastFailure() {
        return Optional.ofNullable(lastFailure);
    }

    @Override
    public synchronized void close() {
        releaseStaged();
        if (committed != null) {
            releaser.accept(committed);
            committed = null;
        }
        planningToken = null;
        committedToken = null;
        phase = Phase.IDLE;
    }

    private boolean matches(GenerationToken token) {
        return token != null && token.equals(planningToken);
    }

    private void requireActive(GenerationToken token, Phase required) {
        if (!matches(token) || phase != required) {
            throw new IllegalStateException("Token is stale or lifecycle phase is not " + required);
        }
    }

    private void releaseStaged() {
        if (staged != null) {
            releaser.accept(staged);
            staged = null;
        }
    }

    public enum Phase {
        IDLE,
        PLANNING,
        STAGED,
        COMMITTED,
        FAILED
    }
}
