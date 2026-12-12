package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import com.teenkung.packforge.paging.internal.mc26_3.render.BackendProbeResult;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/** Shared capability gate for optional mixins and their runtime backend facades. */
public final class OptionalRendererCapabilities implements OptionalRendererProbe {

    private final ClassFileContract contract;
    private BackendProbeResult sodiumLayout;
    private BackendProbeResult irisLayout;

    public OptionalRendererCapabilities(ClassResources resources) {
        this.contract = new ClassFileContract(Objects.requireNonNull(resources, "resources"));
    }

    public static OptionalRendererCapabilities runtime() {
        return RuntimeHolder.INSTANCE;
    }

    @Override
    public BackendProbeResult sodium(ModCompatibilityState mods) {
        if (!mods.loaded("sodium")) {
            return BackendProbeResult.unsupported("Sodium is not loaded");
        }
        if (mods.loaded("iris")) {
            return BackendProbeResult.unsupported("Iris is loaded; select the Iris/Sodium semantic bridge");
        }
        return sodiumLayout();
    }

    @Override
    public BackendProbeResult irisSodium(ModCompatibilityState mods) {
        if (!mods.loaded("sodium") || !mods.loaded("iris")) {
            return BackendProbeResult.unsupported("The Iris bridge requires both Iris and Sodium");
        }
        BackendProbeResult sodium = sodiumLayout();
        return sodium.supported() ? irisLayout() : sodium;
    }

    private synchronized BackendProbeResult sodiumLayout() {
        if (sodiumLayout == null) {
            sodiumLayout = inspect(false);
        }
        return sodiumLayout;
    }

    private synchronized BackendProbeResult irisLayout() {
        if (irisLayout == null) {
            irisLayout = inspect(true);
        }
        return irisLayout;
    }

    private BackendProbeResult inspect(boolean iris) {
        String adapter = iris ? "Iris/Sodium bridge" : "Sodium page-pass backend";
        try {
            if (iris) {
                OptionalRendererContract.verifyIris(contract);
            } else {
                OptionalRendererContract.verifySodium(contract);
            }
            return BackendProbeResult.supported("Verified " + adapter + " binary capabilities");
        } catch (IOException failure) {
            return BackendProbeResult.unsupported("Incompatible " + adapter + ": " + failure.getMessage());
        }
    }

    @FunctionalInterface
    public interface ClassResources {
        /** Opens a classpath resource name, including .class; null means absent. */
        InputStream open(String resourceName) throws IOException;
    }

    private static final class RuntimeHolder {
        private static final OptionalRendererCapabilities INSTANCE = new OptionalRendererCapabilities(
                OptionalRendererCapabilities::openRuntimeResource
        );
    }

    private static InputStream openRuntimeResource(String resourceName) {
        ClassLoader ownerLoader = OptionalRendererCapabilities.class.getClassLoader();
        InputStream resource = ownerLoader == null ? null : ownerLoader.getResourceAsStream(resourceName);
        if (resource != null) {
            return resource;
        }

        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        if (contextLoader != null && contextLoader != ownerLoader) {
            resource = contextLoader.getResourceAsStream(resourceName);
            if (resource != null) {
                return resource;
            }
        }
        return ClassLoader.getSystemResourceAsStream(resourceName);
    }
}
