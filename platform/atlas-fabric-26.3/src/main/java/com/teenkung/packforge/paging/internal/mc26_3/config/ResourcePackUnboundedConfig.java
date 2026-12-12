package com.teenkung.packforge.paging.internal.mc26_3.config;

import java.util.ArrayList;
import java.util.List;

public final class ResourcePackUnboundedConfig {

    public int schemaVersion = 5;
    public boolean enabled = true;
    public Targets targets = new Targets();
    public Pages pages = new Pages();
    public Quality quality = new Quality();
    public LossyFallback lossyFallback = new LossyFallback();
    public Blocks blocks = new Blocks();
    public Compatibility compatibility = new Compatibility();
    public Diagnostics diagnostics = new Diagnostics();
    public Performance performance = new Performance();

    public static final class Targets {
        public boolean blocks = true;
        public boolean items = true;
        public boolean particles = true;
    }

    public static final class Pages {
        /** Zero means automatic, positive values are expert ceilings. */
        public int maxPagesPerAtlas;
        public int maxPageEdge;
        public String memoryBudgetMode = "driver_managed";
        public int managedAtlasMemoryBudgetMiB;
    }

    public static final class Quality {
        public String fidelityPolicy = "strict_lossless";
    }

    public static final class LossyFallback {
        public int minimumSpriteEdge = 16;
        public String resampleFilter = "area";
        public boolean scaleOnlyByPowersOfTwo = true;
        public boolean preserveModelTextureGroups = true;
    }

    public static final class Blocks {
        public boolean enableTerrainPaging = true;
        public List<String> additionalPinnedSprites = new ArrayList<>();
    }

    public static final class Compatibility {
        public String rendererBackend = "auto";
        public boolean enableSodiumBackend = true;
        public boolean enableIrisBridge = true;
    }

    public static final class Diagnostics {
        public boolean writeJsonReportAfterReload;
    }

    /** Bounded-work defaults.  These remain deliberately independent of debug JVM properties. */
    public static final class Performance {
        /** Zero lets the decoder choose a bounded runtime-derived batch size. */
        public int decodeBatchSize;
        /** Zero selects a small processor-derived bounded value. */
        public int maxDecodeBatchesInFlight;
        public int progressHeartbeatSeconds = 5;
        /** Zero is unlimited; deterministic planner operation limits remain internal. */
        public int hardTimeoutSeconds;
    }
}
