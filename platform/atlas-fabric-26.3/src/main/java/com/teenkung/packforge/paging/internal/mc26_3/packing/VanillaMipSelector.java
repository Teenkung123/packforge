package com.teenkung.packforge.paging.internal.mc26_3.packing;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.util.Mth;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

public final class VanillaMipSelector {

    private VanillaMipSelector() {
    }

    public static Selection select(Collection<SpriteContents> sprites, int requestedMipLevel) {
        Objects.requireNonNull(sprites, "sprites");
        return selectDimensions(
                sprites.stream().map(sprite -> new SpriteDimensions(
                        sprite.name().toString(),
                        sprite.width(),
                        sprite.height()
                )).toList(),
                requestedMipLevel
        );
    }

    public static Selection selectDimensions(List<SpriteDimensions> sprites, int requestedMipLevel) {
        if (requestedMipLevel < 0 || requestedMipLevel > 30) {
            throw new IllegalArgumentException("requestedMipLevel must be between 0 and 30");
        }
        if (sprites.isEmpty()) {
            return new Selection(requestedMipLevel, Integer.MAX_VALUE, 1 << requestedMipLevel, List.of());
        }
        int minimumDimension = Integer.MAX_VALUE;
        int lowestOneBit = 1 << requestedMipLevel;
        List<String> limitingSprites = new java.util.ArrayList<>();
        for (SpriteDimensions sprite : sprites) {
            minimumDimension = Math.min(minimumDimension, Math.min(sprite.width(), sprite.height()));
            int spriteLowestOneBit = Math.min(
                    Integer.lowestOneBit(sprite.width()),
                    Integer.lowestOneBit(sprite.height())
            );
            if (spriteLowestOneBit < lowestOneBit) {
                lowestOneBit = spriteLowestOneBit;
                limitingSprites.add(sprite.id());
            }
        }
        int minimumSize = Math.min(minimumDimension, lowestOneBit);
        int selectedMip = Math.min(requestedMipLevel, Mth.log2(minimumSize));
        return new Selection(selectedMip, minimumDimension, lowestOneBit, limitingSprites);
    }

    public record SpriteDimensions(String id, int width, int height) {
        public SpriteDimensions {
            Objects.requireNonNull(id, "id");
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Sprite dimensions must be positive");
            }
        }
    }

    public record Selection(
            int mipLevel,
            int minimumDimension,
            int lowestOneBit,
            List<String> limitingSprites
    ) {
        public Selection {
            limitingSprites = List.copyOf(limitingSprites);
        }
    }
}
