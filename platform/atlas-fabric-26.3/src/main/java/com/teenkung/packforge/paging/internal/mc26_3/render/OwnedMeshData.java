package com.teenkung.packforge.paging.internal.mc26_3.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;

import java.util.concurrent.atomic.AtomicBoolean;

final class OwnedMeshData extends MeshData {

    private final ByteBufferBuilder owner;
    private final AtomicBoolean closed = new AtomicBoolean();

    OwnedMeshData(
            ByteBufferBuilder.Result vertexBuffer,
            DrawState drawState,
            ByteBufferBuilder owner
    ) {
        super(vertexBuffer, drawState);
        this.owner = owner;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        try {
            super.close();
        } finally {
            owner.close();
        }
    }
}
