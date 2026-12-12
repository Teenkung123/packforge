package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** The reload attempt's exclusive SpriteContents owner until a plan is transferred. */
final class AttemptResourceScope implements AutoCloseable {
    private final Map<Identifier, SpriteContents> sprites = new LinkedHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean();

    AttemptResourceScope(Collection<SpriteContents> decoded) {
        for (SpriteContents sprite : decoded) {
            SpriteContents previous = sprites.put(sprite.name(), sprite);
            if (previous != null && previous != sprite) previous.close();
        }
    }

    Map<Identifier, SpriteContents> sprites() {
        return sprites;
    }

    void replace(Identifier id, SpriteContents replacement) {
        SpriteContents previous = sprites.put(id, replacement);
        if (previous != null && previous != replacement) {
            // SpriteContentsScaler has already released a successful source; removing it
            // from the scope prevents a later duplicate close.
        }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        Map<SpriteContents, Boolean> seen = new IdentityHashMap<>();
        for (SpriteContents sprite : sprites.values()) {
            if (seen.put(sprite, Boolean.TRUE) == null) sprite.close();
        }
        sprites.clear();
    }
}
