package com.teenkung.packforge.paging.internal.mc26_3.compat.sodium;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.BuilderTaskOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;

public final class SodiumGenerationGuard {

    private SodiumGenerationGuard() {
    }

    public static Collection<BuilderTaskOutput> currentOutputs(Collection<BuilderTaskOutput> outputs) {
        long currentGeneration = SodiumCompatBootstrap.currentRegistry().generation();
        List<BuilderTaskOutput> accepted = new ArrayList<>(outputs.size());
        for (BuilderTaskOutput output : outputs) {
            if (output instanceof ChunkBuildOutput
                && ((SodiumGenerationCarrier) output).resourcepackunbounded$generation() != currentGeneration) {
                SodiumCompatDiagnostics.recordStaleOutput();
                continue;
            }
            accepted.add(output);
        }
        return accepted;
    }
}
