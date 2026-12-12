package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.mojang.logging.LogUtils;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.AtlasLosslessException;
import com.teenkung.packforge.paging.internal.mc26_3.fallback.TranslucentSinglePageOverflowException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/** One client reload. The staged manager and the exact prepared sprites move together. */
public final class AtlasCandidate implements PreparableReloadListener, ReloadInstance {
    private final CloseableResourceManager candidate;
    private final Selection previous;
    private final Selection requested = Selection.capture();
    private final long generation = AtlasPageRegistry.instance().generation();
    private final Runnable publish;
    private boolean published;
    private ReloadInstance delegate;
    private CompletableFuture<Void> completion;

    public AtlasCandidate(CloseableResourceManager candidate, Selection previous, Runnable publish) {
        this.candidate = candidate;
        this.previous = previous;
        this.publish = publish;
    }

    public record Selection(List<String> ids, List<String> enabled, List<String> incompatible) {
        public static Selection capture() {
            Minecraft client = Minecraft.getInstance();
            return new Selection(List.copyOf(client.getResourcePackRepository().getSelectedIds()),
                    List.copyOf(client.options.resourcePacks), List.copyOf(client.options.incompatibleResourcePacks));
        }

        void restore() {
            Minecraft client = Minecraft.getInstance();
            client.getResourcePackRepository().setSelected(ids);
            if (!enabled.equals(client.options.resourcePacks) || !incompatible.equals(client.options.incompatibleResourcePacks)) {
                client.options.resourcePacks = new ArrayList<>(enabled);
                client.options.incompatibleResourcePacks = new ArrayList<>(incompatible);
                client.options.save();
            }
        }
    }

    @Override
    public CompletableFuture<Void> reload(SharedState state, Executor prepare, PreparationBarrier barrier, Executor apply) {
        var context = state.get(ResourcePackUnboundedReloadContext.STATE_KEY);
        // First in the application chain. No listener can apply until every preparation succeeds.
        return barrier.wait(Unit.INSTANCE).thenRunAsync(() -> {
            if (state.resourceManager() != candidate || context.resourceManager() != candidate) {
                throw new IllegalStateException("Mismatched atlas preparation context");
            }
            if (generation != AtlasPageRegistry.instance().generation() || !requested.equals(Selection.capture())) {
                throw new Refused("Resource selection or atlas generation changed during preparation");
            }
            long bytes = context.validateReplacement();
            publish.run();
            published = true;
            LogUtils.getLogger().info("Accepted prepared block atlas generation {} ({} estimated bytes)", context.generation(), bytes);
        }, apply);
    }

    // SimpleReloadInstance completes on the first failure. Other listeners can
    // still have reads queued against this manager, including nested submissions.
    private final AtomicInteger preparing = new AtomicInteger(1);
    private final CompletableFuture<Void> drained = new CompletableFuture<>();

    public Executor counted(Executor prepare) {
        return task -> {
            preparing.incrementAndGet();
            try {
                prepare.execute(() -> {
                    try { task.run(); }
                    finally { release(); }
                });
            } catch (java.util.concurrent.RejectedExecutionException rejected) {
                release();
                throw rejected;
            }
        };
    }

    private void release() {
        if (preparing.decrementAndGet() == 0) drained.complete(null);
    }

    public AtlasCandidate track(ReloadInstance reload, Executor apply) {
        delegate = reload;
        completion = reload.done().handle((ignored, error) -> {
            release();
            return error;
        }).thenCompose(error -> drained.thenApplyAsync(ignored -> {
            if (error == null) {
                if (!published) throw new IllegalStateException("Missing atlas publication barrier");
                return null;
            }
            Throwable cause = error;
            while (cause instanceof CompletionException && cause.getCause() != null) cause = cause.getCause();
            if (!published) {
                candidate.close();
                if (cause instanceof Refused || cause instanceof AtlasLosslessException
                        || cause instanceof TranslucentSinglePageOverflowException) {
                    if (generation == AtlasPageRegistry.instance().generation() && requested.equals(Selection.capture())) {
                        previous.restore();
                    }
                    LogUtils.getLogger().warn("Declined candidate before apply, retaining generation {}. {}", generation, cause.getMessage());
                    SystemToast.add(Minecraft.getInstance().gui.toastManager(), SystemToast.SystemToastId.PACK_LOAD_FAILURE,
                            Component.literal("PackForge"), Component.translatable("packforge.atlas.replacement_declined"));
                    return null;
                }
            }
            throw new CompletionException(cause);
        }, apply));
        return this;
    }

    @Override public CompletableFuture<?> done() { return completion; }
    @Override public float getActualProgress() { return completion.isDone() ? 1.0F : delegate.getActualProgress(); }

    static final class Refused extends RuntimeException {
        Refused(String message) { super(message); }
    }
}
