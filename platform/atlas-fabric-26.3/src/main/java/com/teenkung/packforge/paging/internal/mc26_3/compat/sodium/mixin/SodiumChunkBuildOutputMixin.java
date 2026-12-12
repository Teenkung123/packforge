package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.mixin;

import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumGenerationCarrier;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ChunkBuildOutput.class, remap = false)
public abstract class SodiumChunkBuildOutputMixin implements SodiumGenerationCarrier {

    @Unique
    private long resourcepackunbounded$generation;

    @Override
    public long resourcepackunbounded$generation() {
        return resourcepackunbounded$generation;
    }

    @Override
    public void resourcepackunbounded$setGeneration(long generation) {
        resourcepackunbounded$generation = generation;
    }
}
