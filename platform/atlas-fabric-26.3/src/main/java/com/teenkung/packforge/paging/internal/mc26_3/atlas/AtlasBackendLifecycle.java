package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import com.teenkung.packforge.paging.internal.mc26_3.render.AtlasPagingCapabilities;
import java.util.List;

/**
 * Transaction boundary implemented by the selected terrain backend. Staging
 * happens before common registry publication; activation happens afterwards.
 */
public interface AtlasBackendLifecycle {

    AtlasBackendLifecycle IMMEDIATE = new AtlasBackendLifecycle() {
        @Override
        public void stage(long generation, List<AtlasPageSnapshot> snapshots) {
        }

        @Override
        public void activate(long generation) {
            AtlasGenerationRetirement.acknowledge(generation);
        }

        @Override
        public void rollback(long generation, Throwable failure) {
        }

        @Override
        public AtlasPagingCapabilities capabilities() {
            return AtlasPagingCapabilities.dynamic(true, false);
        }
    };

    void stage(long generation, List<AtlasPageSnapshot> snapshots);

    void activate(long generation);

    void rollback(long generation, Throwable failure);

    AtlasPagingCapabilities capabilities();
}
