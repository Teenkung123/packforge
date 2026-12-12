package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.texture.SpriteContents;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DecodedAtlasInput implements AutoCloseable {

    private final AtlasFamily family;
    private final int hardwareMaximumEdge;
    private final int requestedMipLevel;
    private final Executor executor;
    private final AttemptResourceScope resources;
    private final AtomicBoolean ownershipTransferred = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();

    public DecodedAtlasInput(
            AtlasFamily family,
            int hardwareMaximumEdge,
            int requestedMipLevel,
            Collection<SpriteContents> sprites,
            Executor executor
    ) {
        this.family = Objects.requireNonNull(family, "family");
        if (hardwareMaximumEdge <= 0 || requestedMipLevel < 0) {
            throw new IllegalArgumentException("Invalid decoded atlas bounds");
        }
        this.hardwareMaximumEdge = hardwareMaximumEdge;
        this.requestedMipLevel = requestedMipLevel;
        this.executor = Objects.requireNonNull(executor, "executor");
        this.resources = new AttemptResourceScope(sprites);
    }

    private boolean scaledSource;
    DecodedAtlasInput withScaledSource(boolean scaled) {
        scaledSource = scaled;
        return this;
    }
    boolean hasScaledSource() { return scaledSource; }

    public AtlasFamily family() {
        return family;
    }

    public int hardwareMaximumEdge() {
        return hardwareMaximumEdge;
    }

    public int requestedMipLevel() {
        return requestedMipLevel;
    }

    public Executor executor() {
        return executor;
    }

    public Map<net.minecraft.resources.Identifier, SpriteContents> sprites() {
        return resources.sprites();
    }

    public void replace(net.minecraft.resources.Identifier id, SpriteContents replacement) {
        SpriteContents current = resources.sprites().get(id);
        if (current == null) {
            throw new IllegalArgumentException("Cannot replace an unknown sprite: " + id);
        }
        if (current == replacement) {
            return;
        }
        resources.replace(id, Objects.requireNonNull(replacement, "replacement"));
    }

    public void transferOwnership() {
        if (closed.get() || !ownershipTransferred.compareAndSet(false, true)) {
            throw new IllegalStateException("Decoded atlas ownership cannot be transferred");
        }
    }

    @Override
    public void close() {
        if (ownershipTransferred.get() || !closed.compareAndSet(false, true)) {
            return;
        }
        resources.close();
    }
}
