package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.core.control.BoundedBatchRunner;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceList;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

public final class PagedAtlasLoader {

    public CompletableFuture<SpriteLoader.Preparations> load(
            AtlasFamily family,
            ResourceManager resources,
            Identifier definitionId,
            int maximumEdge,
            int requestedMip,
            Executor executor,
            Set<MetadataSectionType<?>> metadata,
            ResourcePackUnboundedReloadContext context
    ) {
        var resized = new java.util.concurrent.atomic.AtomicBoolean();
        SpriteResourceLoader resourceLoader = StaticBlockSpriteFallback.wrap(SpriteResourceLoader.create(metadata),
                resources, maximumEdge, requestedMip, ResourcePackUnboundedReloadCoordinator.currentAnisotropyBit(), resized);
        context.sourceListStarted(family);
        return CompletableFuture
                .supplyAsync(() -> SpriteSourceList.load(resources, definitionId).list(resources), executor)
                .thenApply(loaders -> {
                    context.sourceListCompleted(family, loaders.size());
                    return loaders;
                })
                .thenCompose(loaders -> runEachSupplierOnce(loaders, resourceLoader, executor, context, family))
                .thenApply(contents -> {
                    context.decodeCompleted(family, contents.size());
                    return contents;
                })
                .thenCompose(contents -> context.submitDecoded(new DecodedAtlasInput(
                        family,
                        maximumEdge,
                        requestedMip,
                        contents,
                        executor
                ).withScaledSource(resized.get())))
                .thenApply(plan -> {
                    context.index(plan);
                    return plan.logicalPreparations();
                })
                .whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        context.decodeFailed(family);
                        context.fail(unwrap(failure));
                    }
                });
    }

    private static CompletableFuture<List<SpriteContents>> runEachSupplierOnce(
            List<SpriteSource.Loader> loaders,
            SpriteResourceLoader resourceLoader,
            Executor executor,
            ResourcePackUnboundedReloadContext context,
            AtlasFamily family
    ) {
        return BoundedBatchRunner.run(loaders.stream().<java.util.function.Supplier<SpriteContents>>map(
                        loader -> () -> loader.get(resourceLoader)).toList(),
                context.config().performance().effectiveDecodeBatchSize(loaders.size()),
                context.config().performance().effectiveMaxDecodeBatchesInFlight(), executor,
                context.planningControl(), progress -> context.decodeBatchCompleted(family,
                        progress.completedBatches(), progress.totalBatches(), progress.completedItems(), progress.totalItems()),
                SpriteContents::close)
                .thenApply(contents -> contents.stream().filter(Objects::nonNull).toList());
    }

    private static Throwable unwrap(Throwable failure) {
        Throwable current = Objects.requireNonNull(failure, "failure");
        while ((current instanceof CompletionException
                || current instanceof java.util.concurrent.ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
