package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import com.teenkung.packforge.paging.internal.mc26_3.config.EffectiveResourcePackUnboundedConfig;
import java.util.ArrayList;
import java.util.List;

public final class MixinActivationRules {

    private static final OptionalRendererCapabilities OPTIONAL_RENDERER_CAPABILITIES =
        OptionalRendererCapabilities.runtime();

    private MixinActivationRules() {
    }

    public static MixinActivationPlan evaluate(ModCompatibilityState state) {
        return evaluate(state, OPTIONAL_RENDERER_CAPABILITIES);
    }

    static MixinActivationPlan evaluate(
        ModCompatibilityState state,
        OptionalRendererProbe optionalRendererCapabilities
    ) {
        ArrayList<String> diagnostics = new ArrayList<>();
        boolean sodiumLoaded = state.loaded("sodium");
        boolean irisLoaded = state.loaded("iris");
        if (state.rendererReplacementDetected() && !sodiumLoaded) {
            diagnostics.add("Unknown renderer replacement detected; block terrain paging is fail-closed");
            return new MixinActivationPlan(true, false, false, false, true, "single_page", diagnostics);
        }
        if (irisLoaded && !sodiumLoaded) {
            diagnostics.add("Iris is loaded without Sodium; block terrain paging is fail-closed");
            return new MixinActivationPlan(true, false, false, false, true, "single_page", diagnostics);
        }
        if (irisLoaded) {
            var probe = optionalRendererCapabilities.irisSodium(state);
            if (!probe.supported()) {
                diagnostics.add("Iris/Sodium binary compatibility rejected; block terrain paging is fail-closed: "
                    + probe.detail());
                return new MixinActivationPlan(
                    true, false, false, false, true, "single_page", diagnostics
                );
            }
            diagnostics.add("Detected Iris/Sodium bridge selected");
            return new MixinActivationPlan(true, false, true, true, false, "iris_sodium", diagnostics);
        }
        if (sodiumLoaded) {
            var probe = optionalRendererCapabilities.sodium(state);
            if (!probe.supported()) {
                diagnostics.add("Sodium binary compatibility rejected; block terrain paging is fail-closed: "
                    + probe.detail());
                return new MixinActivationPlan(
                    true, false, false, false, true, "single_page", diagnostics
                );
            }
            diagnostics.add("Detected Sodium backend selected");
            return new MixinActivationPlan(true, false, true, false, false, "sodium", diagnostics);
        }
        diagnostics.add("Vanilla terrain backend selected");
        return new MixinActivationPlan(true, true, false, false, false, "vanilla", diagnostics);
    }

    public static MixinActivationPlan constrain(
        MixinActivationPlan detected,
        ModCompatibilityState state,
        EffectiveResourcePackUnboundedConfig config
    ) {
        ArrayList<String> diagnostics = new ArrayList<>(detected.diagnostics());
        String requested = config.compatibility().rendererBackend();
        if (!config.enabled()
            || !config.targets().blocks()
            || !config.blocks().enableTerrainPaging()
            || requested.equals("single_page")) {
            diagnostics.add("Configuration selected bounded single-page block terrain");
            return singlePage(diagnostics);
        }

        if (requested.equals("vanilla")) {
            if (state.loaded("sodium") || state.rendererReplacementDetected()) {
                diagnostics.add("Vanilla backend was requested but a renderer replacement owns terrain");
                return singlePage(diagnostics);
            }
            return new MixinActivationPlan(true, true, false, false, false, "vanilla", diagnostics);
        }
        if (requested.equals("sodium")) {
            if (!detected.sodium() || detected.iris() || !config.compatibility().enableSodiumBackend()) {
                diagnostics.add("Requested Sodium backend is unavailable or conflicts with Iris");
                return singlePage(diagnostics);
            }
            return new MixinActivationPlan(true, false, true, false, false, "sodium", diagnostics);
        }
        if (requested.equals("iris_sodium")) {
            if (!detected.iris()
                || !config.compatibility().enableSodiumBackend()
                || !config.compatibility().enableIrisBridge()) {
                diagnostics.add("Requested Iris/Sodium backend is unavailable");
                return singlePage(diagnostics);
            }
            return detected;
        }

        if (detected.iris()
            && (!config.compatibility().enableSodiumBackend()
            || !config.compatibility().enableIrisBridge())) {
            diagnostics.add("Iris/Sodium stack detected but its configured adapter is disabled");
            return singlePage(diagnostics);
        }
        if (detected.sodium() && !config.compatibility().enableSodiumBackend()) {
            diagnostics.add("Sodium detected but its configured adapter is disabled");
            return singlePage(diagnostics);
        }
        return detected;
    }

    private static MixinActivationPlan singlePage(List<String> diagnostics) {
        return new MixinActivationPlan(
            true,
            false,
            false,
            false,
            true,
            "single_page",
            diagnostics
        );
    }

}
