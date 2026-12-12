package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.mc26_3.fallback.SpriteContentsScaler;
import com.teenkung.packforge.paging.internal.mc26_3.packing.VanillaSpriteFootprint;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.LoggerFactory;

/** Restrict resizing to ordinary stand-alone, opaque vanilla cube textures. */
final class StaticBlockSpriteFallback {
    private static final Set<String> SAFE = Set.of("block/stone", "block/granite", "block/polished_granite",
            "block/diorite", "block/andesite", "block/dirt", "block/cobblestone");
    private static final long MAX_SOURCE_PIXELS = 16L * 1024 * 1024;

    static SpriteResourceLoader wrap(SpriteResourceLoader vanilla, ResourceManager resources, int edge,
                                    int mip, int anisotropy, AtomicBoolean resized) {
        return (id, resource) -> {
            int width, height;
            try (var header = new DataInputStream(resource.open())) {
                if (header.readLong() != 0x89504e470d0a1a0aL || header.readInt() != 13
                        || header.readInt() != 0x49484452) throw new IOException("Invalid PNG header");
                width = header.readInt();
                height = header.readInt();
            } catch (IOException invalid) {
                throw new UncheckedIOException("Could not inspect block texture " + id, invalid);
            }
            if (width < 1 || height < 1 || (long)width * height > MAX_SOURCE_PIXELS)
                throw new AtlasCandidate.Refused("Block texture exceeds bounded decode limit: " + id + " " + width + "x" + height);
            if (VanillaSpriteFootprint.slotDimension(width, mip, anisotropy) <= edge
                    && VanillaSpriteFootprint.slotDimension(height, mip, anisotropy) <= edge) return vanilla.loadSprite(id, resource);
            if (!id.getNamespace().equals("minecraft") || !SAFE.contains(id.getPath())) return vanilla.loadSprite(id, resource);
            String path = "textures/" + id.getPath();
            for (String suffix : new String[]{".png.mcmeta", "_n.png", "_s.png", "_e.png", "_mer.png"}) {
                if (resources.getResource(Identifier.withDefaultNamespace(path + suffix)).isPresent())
                    // Metadata can describe many individually fitting frames in a tall PNG.
                    // The planner checks decoded frame footprints; this fallback never rescales these.
                    return vanilla.loadSprite(id, resource);
            }
            int divisor = 1;
            while (VanillaSpriteFootprint.slotDimension(width / divisor, mip, anisotropy) > edge
                    || VanillaSpriteFootprint.slotDimension(height / divisor, mip, anisotropy) > edge) {
                divisor *= 2;
                if (width % divisor != 0 || height % divisor != 0)
                    throw new AtlasCandidate.Refused("Cannot preserve aspect ratio of oversized " + id);
            }
            SpriteContents source = vanilla.loadSprite(id, resource);
            if (source == null) throw new IllegalArgumentException("Missing oversized texture " + id);
            try {
                if (source.getClass() != SpriteContents.class || source.isAnimated() || source.width() != width
                        || source.height() != height) throw new AtlasCandidate.Refused("Unsupported oversized sprite " + id);
                SpriteContents result = new SpriteContentsScaler().scale(source, divisor, "area");
                resized.set(true);
                LoggerFactory.getLogger("PackForge/ExperimentalAtlasPaging").warn(
                        "Resized oversized static block {} from {}x{} to {}x{} (page limit {})",
                        id, width, height, result.width(), result.height(), edge);
                return result;
            } catch (RuntimeException | Error failure) {
                source.close();
                throw failure;
            }
        };
    }
    private StaticBlockSpriteFallback() {}
}
