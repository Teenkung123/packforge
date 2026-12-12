package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.mc26_3.compatibility.EarlyCompatibilitySnapshot;
import com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatDiagnostics;
import com.teenkung.packforge.paging.internal.mc26_3.platform.PlatformEnvironment;

import java.util.LinkedHashMap;
import java.util.Map;

public final class FabricOptionalCompatBootstrap {

    private FabricOptionalCompatBootstrap() {
    }

    public static void register(
        PlatformEnvironment environment,
        EarlyCompatibilitySnapshot snapshot
    ) {
        if (environment.isModLoaded("sodium") && snapshot.activationPlan().sodium()) {
            registerSodium(snapshot);
        }
        if (environment.isModLoaded("iris") && snapshot.activationPlan().iris()) {
            registerIris(snapshot);
        }
    }

    private static void registerSodium(EarlyCompatibilitySnapshot snapshot) {
        com.teenkung.packforge.paging.internal.mc26_3.compat.sodium.SodiumCompatBootstrap.register(snapshot);
    }

    private static void registerIris(EarlyCompatibilitySnapshot snapshot) {
        com.teenkung.packforge.paging.internal.mc26_3.compat.iris.IrisCompatBootstrap.register(snapshot);
    }

    static Map<String, Map<String, String>> diagnostics(
            PlatformEnvironment environment,
            EarlyCompatibilitySnapshot snapshot
    ) {
        Map<String, Map<String, String>> diagnostics = new LinkedHashMap<>();
        if (environment.isModLoaded("sodium") && snapshot.activationPlan().sodium()) {
            var state = SodiumCompatDiagnostics.snapshot();
            Map<String, String> sodium = new LinkedHashMap<>();
            sodium.put("registered", Boolean.toString(state.registered()));
            sodium.put("generation", Long.toString(state.generation()));
            sodium.put("pageCount", Integer.toString(state.pageCount()));
            sodium.put("routedQuads", Long.toString(state.routedQuads()));
            sodium.put("lazyBuilders", Long.toString(state.lazyBuilders()));
            sodium.put("staleOutputsRejectedSafely", Long.toString(state.staleOutputs()));
            sodium.put("staleOutputsAccepted", "0");
            sodium.put("rebuildRequests", Long.toString(state.rebuildRequests()));
            sodium.put("fluidModelValidations", Long.toString(state.fluidModelValidations()));
            sodium.put("canonicalTranslucentPassthroughs",
                    Long.toString(state.canonicalTranslucentPassthroughs()));
            sodium.put("translucentBuildAudits", Long.toString(state.translucentBuildAudits()));
            sodium.put("translucentSplitBuilds", Long.toString(SodiumCompatDiagnostics.translucentSplitBuildCount()));
            sodium.put("translucentInputQuads", Long.toString(state.translucentInputQuads()));
            sodium.put("translucentMeshQuads", Long.toString(state.translucentMeshQuads()));
            sodium.put("translucentIndexQuads", Long.toString(state.translucentIndexQuads()));
            sodium.put("translucentMeshUploads", Long.toString(state.translucentMeshUploads()));
            sodium.put("translucentBuildMismatches",
                    Long.toString(state.translucentBuildMismatches()));
            sodium.put("failures", Long.toString(state.failures()));
            sodium.put("lastFailure", state.lastFailure());
            sodium.put("activationStatus", state.activationStatus());
            sodium.put("stagedGeneration", Long.toString(state.stagedGeneration()));
            sodium.put("pendingGeneration", Long.toString(state.pendingGeneration()));
            sodium.put("activeGeneration", Long.toString(state.activeGeneration()));
            sodium.put("activationFailure", state.activationFailure());
            diagnostics.put("sodium", Map.copyOf(sodium));
        }
        if (environment.isModLoaded("iris") && snapshot.activationPlan().iris()) {
            com.teenkung.packforge.paging.internal.mc26_3.compat.iris.IrisCompatDiagnostics
                    .synchronizeActivation(
                            com.teenkung.packforge.paging.internal.mc26_3.compat.sodium
                                    .SodiumCompatBootstrap.activationSnapshot()
                    );
            var state = com.teenkung.packforge.paging.internal.mc26_3.compat.iris.IrisCompatDiagnostics.snapshot();
            Map<String, String> iris = new LinkedHashMap<>();
            iris.put("registered", Boolean.toString(state.registered()));
            iris.put("generation", Long.toString(state.generation()));
            iris.put("physicalPageCount", Integer.toString(state.physicalPageCount()));
            iris.put("semanticUnwraps", Long.toString(state.semanticUnwraps()));
            iris.put("pbrOwnership", state.pbrOwnership());
            iris.put("stagedGeneration", Long.toString(state.stagedGeneration()));
            iris.put("stagedPhysicalPageCount", Integer.toString(state.stagedPhysicalPageCount()));
            iris.put("activationStatus", state.activationStatus());
            diagnostics.put("iris", Map.copyOf(iris));
        }
        return Map.copyOf(diagnostics);
    }
}
