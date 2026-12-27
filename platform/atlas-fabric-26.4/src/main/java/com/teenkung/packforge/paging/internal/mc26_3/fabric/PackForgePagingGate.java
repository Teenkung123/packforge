package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Set;

public final class PackForgePagingGate implements net.fabricmc.api.ClientModInitializer {
    @Override public void onInitializeClient() {
        com.teenkung.packforge.client.config.AtlasPagingAvailability.register(supported(), enabled());
        if (enabled()) new ResourcePackUnboundedFabricClient().onInitializeClient();
    }
    // Capture the same preference for early mixin selection and the live device check.
    private static final String PREFERRED_BACKEND = preferredBackend();
    private static final String UNAVAILABLE = unavailableReason();
    private static final boolean ENABLED = read();

    static boolean enabled() { return ENABLED; }
    private static boolean supported() { return UNAVAILABLE == null; }

    private static String preferredBackend() {
        try (var lines = Files.lines(FabricLoader.getInstance().getGameDir().resolve("options.txt"))) {
            var saved = lines.filter(line -> line.startsWith("preferredGraphicsBackend:")).toList();
            if (saved.size() != 1) return null;
            return switch (saved.getFirst()) {
                case "preferredGraphicsBackend:\"opengl\"" -> "OpenGL";
                case "preferredGraphicsBackend:\"vulkan\"" -> "Vulkan";
                default -> null;
            };
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }

    public static boolean matchesDevice(String backendName) {
        return PREFERRED_BACKEND != null && PREFERRED_BACKEND.equals(backendName);
    }

    private static String unavailableReason() {
        var loader = FabricLoader.getInstance();
        if (loader.isModLoaded("resourcepackunbounded")) return "external ResourcePackUnbounded owns atlas paging";
        if (!version("minecraft").equals("26.4.1") || !Set.of("0.20.0", "0.20.1").contains(version("fabricloader"))
                || !version("sodium").equals("0.9.4+mc26.4"))
            return "requires Minecraft 26.4.1, Fabric Loader 0.20.0 or 0.20.1, and Sodium 0.9.4";
        // Sodium includes its required Fabric modules. A full API install is optional.
        String modules = switch (version("fabric-api")) {
            case "", "0.169.2+26.4" -> "/packforge-paging-fabric-baseline.properties";
            case "0.169.3+26.4" -> "/packforge-paging-fabric-modules.properties";
            case "0.170.1+26.4.1" -> "/packforge-paging-fabric-26.4.1.properties";
            default -> null;
        };
        if (modules == null) return "untested Fabric API version";
        // Mixins are selected before the device exists. A forced backend or an
        // implicit default can override the saved preference, so opt in narrowly.
        for (String arg : loader.getLaunchArguments(false)) {
            if (arg.startsWith("--graphicsBackend")) return "a forced graphics backend is not supported";
        }
        if (PREFERRED_BACKEND == null) return "select OpenGL or Vulkan explicitly and restart";
        var components = new java.util.Properties();
        try (var stream = PackForgePagingGate.class.getResourceAsStream(modules)) {
            if (stream == null) return "tested Fabric component list is missing";
            components.load(stream);
        } catch (IOException failure) {
            return "could not read tested Fabric component list";
        }
        for (var mod : loader.getAllMods()) {
            var id = mod.getMetadata().getId();
            if (Set.of("minecraft", "java", "fabricloader", "mixinextras", "packforge", "sodium", "modmenu").contains(id)) continue;
            if (loader.isDevelopmentEnvironment() && id.equals("resourcepackunbounded-qa")) continue;
            if (!mod.getMetadata().getVersion().getFriendlyString().equals(components.getProperty(id)))
                return "untested renderer or mod: " + id;
        }
        return null;
    }

    private static boolean read() {
        var file = FabricLoader.getInstance().getConfigDir().resolve("packforge.json");
        if (!Files.isRegularFile(file)) return false;
        try (var reader = Files.newBufferedReader(file)) {
            var config = JsonParser.parseReader(reader).getAsJsonObject();
            if (config.has("largeAtlasFixerEnabled") && !config.get("largeAtlasFixerEnabled").getAsBoolean()) return false;
            var value = config.get("experimentalBlockAtlasPaging");
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean() || !value.getAsBoolean()) return false;
            if (!supported()) org.slf4j.LoggerFactory.getLogger("PackForge/ExperimentalAtlasPaging")
                    .info("Internal paging unavailable: {}", UNAVAILABLE);
            return supported();
        } catch (IOException | RuntimeException invalid) {
            return false;
        }
    }

    private static String version(String id) {
        return FabricLoader.getInstance().getModContainer(id)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }
}
