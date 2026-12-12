package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.api.FallbackResizeServices;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedReloadCoordinator;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.ResourcePackUnboundedServiceImpl;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilityState;
import com.teenkung.packforge.paging.internal.mc26_3.compatibility.ModCompatibilityState;
import com.teenkung.packforge.paging.internal.mc26_3.config.ResourcePackUnboundedConfigManager;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ResourcePackUnboundedFabricClient implements ClientModInitializer {

    public static final String MOD_ID = "resourcepackunbounded";
    public static final String MIXIN_SMOKE_PROPERTY =
            "resourcepackunbounded.debug.mixinSmoke";
    public static final String MIXIN_SMOKE_READY_MARKER =
            "RPU_MIXIN_SMOKE_READY";
    public static final Logger LOGGER = LoggerFactory.getLogger("PackForge/ExperimentalAtlasPaging");

    @Override
    public void onInitializeClient() {
        if (!PackForgePagingGate.enabled()) return;
        FabricPlatformEnvironment environment = new FabricPlatformEnvironment();
        var config = ResourcePackUnboundedConfigManager.load();

        EarlyCompatibilitySnapshot early = EarlyCompatibilityState.snapshot().orElseThrow(
            () -> new IllegalStateException("Early compatibility snapshot was not initialized")
        );
        ModCompatibilityState current = new ModCompatibilityState(
            environment.loadedModVersions(),
            environment.isDevelopmentEnvironment(),
            Set.of("canvas", "nvidium", "vulkanmod", "voxy").stream().anyMatch(environment::isModLoaded)
        );
        if (!early.matches(current)) {
            LOGGER.error("Loaded mod set changed after mixin selection; block paging is disabled for this session");
            return;
        }

        ResourcePackUnboundedServiceImpl apiService = ResourcePackUnboundedReloadCoordinator.bootstrap(
            config,
            !early.activationPlan().forceSinglePageBlocks()
        );
        FallbackResizeServices.load(getClass().getClassLoader())
            .forEach(apiService::registerFallbackService);
        FabricOptionalCompatBootstrap.register(environment, early);
        ResourcePackUnboundedReloadCoordinator.instance().setBackendLifecycle(
                new FabricAtlasBackendLifecycle(early)
        );
        FabricDiagnosticsRuntime diagnostics = new FabricDiagnosticsRuntime(environment, early, config);
        ResourcePackUnboundedReloadCoordinator.instance().setAttemptCompletedListener(
                diagnostics::onAttemptCompleted
        );
        ResourcePackUnboundedReloadCoordinator.instance().setBackendStateListener(
                diagnostics::onBackendStateChanged
        );
        LOGGER.info(
            "Initialized with backend={}, enabled={}, configWarnings={}",
            early.activationPlan().terrainBackend(),
            config.enabled(),
            config.warnings().size()
        );
    }
}
