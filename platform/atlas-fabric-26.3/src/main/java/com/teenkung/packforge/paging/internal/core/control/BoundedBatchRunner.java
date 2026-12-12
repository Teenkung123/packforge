package com.teenkung.packforge.paging.internal.core.control;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Executes ordered suppliers once, with a bounded number of executor batches in flight. */
public final class BoundedBatchRunner {

    private BoundedBatchRunner() {
    }

    public record Progress(int completedBatches, int totalBatches, int completedItems, int totalItems) {
    }

    public static <T> CompletableFuture<List<T>> run(
            List<? extends Supplier<? extends T>> suppliers,
            int batchSize,
            int maxInFlight,
            Executor executor,
            PlanningControl control,
            Consumer<Progress> progress
    ) {
        return run(suppliers, batchSize, maxInFlight, executor, control, progress, ignored -> { });
    }

    /** The discard callback runs after all already-started batches have quiesced. */
    public static <T> CompletableFuture<List<T>> run(
            List<? extends Supplier<? extends T>> suppliers,
            int batchSize,
            int maxInFlight,
            Executor executor,
            PlanningControl control,
            Consumer<Progress> progress,
            Consumer<? super T> discard
    ) {
        Objects.requireNonNull(suppliers, "suppliers");
        Objects.requireNonNull(executor, "executor");
        Objects.requireNonNull(control, "control");
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(discard, "discard");
        if (batchSize < 1) throw new IllegalArgumentException("batchSize must be positive");
        if (maxInFlight < 1 || maxInFlight > 8) {
            throw new IllegalArgumentException("maxInFlight must be in [1, 8]");
        }
        List<Supplier<? extends T>> ordered = List.copyOf(suppliers);
        if (ordered.isEmpty()) return CompletableFuture.completedFuture(List.of());
        return new Coordinator<>(ordered, batchSize, maxInFlight, executor, control, progress, discard).start();
    }

    private static final class Coordinator<T> {
        private final List<Supplier<? extends T>> suppliers;
        private final int batchSize;
        private final int maxInFlight;
        private final Executor executor;
        private final PlanningControl control;
        private final Consumer<Progress> progress;
        private final Consumer<? super T> discard;
        private final List<T> results;
        private final CompletableFuture<List<T>> result = new CompletableFuture<>();
        private final AtomicReference<Throwable> failure = new AtomicReference<>();
        private int nextBatch;
        private int activeBatches;
        private int completedBatches;
        private int completedItems;

        private Coordinator(List<Supplier<? extends T>> suppliers, int batchSize, int maxInFlight, Executor executor,
                            PlanningControl control, Consumer<Progress> progress, Consumer<? super T> discard) {
            this.suppliers = suppliers;
            this.batchSize = batchSize;
            this.maxInFlight = maxInFlight;
            this.executor = executor;
            this.control = control;
            this.progress = progress;
            this.discard = discard;
            this.results = new ArrayList<>(java.util.Collections.nCopies(suppliers.size(), null));
        }

        private CompletableFuture<List<T>> start() {
            synchronized (this) { launchAvailable(); }
            return result;
        }

        private void launchAvailable() {
            int totalBatches = (suppliers.size() + batchSize - 1) / batchSize;
            while (failure.get() == null && activeBatches < maxInFlight && nextBatch < totalBatches) {
                int batch = nextBatch++;
                activeBatches++;
                int from = batch * batchSize;
                int to = Math.min(suppliers.size(), from + batchSize);
                CompletableFuture.runAsync(() -> runBatch(from, to), executor)
                        .whenComplete((ignored, thrown) -> completeBatch(thrown));
            }
            finishIfQuiescent();
        }

        private void runBatch(int from, int to) {
            for (int index = from; index < to; index++) {
                control.checkDeadline();
                results.set(index, suppliers.get(index).get());
            }
        }

        private void completeBatch(Throwable thrown) {
            synchronized (this) {
                activeBatches--;
                if (thrown != null) {
                    Throwable cause = unwrap(thrown);
                    if (failure.compareAndSet(null, cause)) control.cancel("Decode batch failed: " + cause.getMessage());
                } else {
                    completedBatches++;
                    completedItems = Math.min(suppliers.size(), completedItems + batchSize);
                    progress.accept(new Progress(completedBatches, (suppliers.size() + batchSize - 1) / batchSize,
                            completedItems, suppliers.size()));
                }
                launchAvailable();
            }
        }

        private void finishIfQuiescent() {
            if (activeBatches != 0) return;
            Throwable thrown = failure.get();
            if (thrown != null) {
                results.stream().filter(Objects::nonNull).forEach(discard);
                result.completeExceptionally(thrown);
            }
            else if (nextBatch >= (suppliers.size() + batchSize - 1) / batchSize) result.complete(List.copyOf(results));
        }

        private static Throwable unwrap(Throwable failure) {
            return failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
        }
    }
}
