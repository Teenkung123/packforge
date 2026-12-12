package com.teenkung.packforge.paging.internal.mc26_3.fabric;

import com.teenkung.packforge.paging.internal.mc26_3.platform.PlatformEnvironment;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricPlatformEnvironment implements PlatformEnvironment {

    private final FabricLoader loader = FabricLoader.getInstance();

    @Override
    public boolean isModLoaded(String modId) {
        return loader.isModLoaded(modId);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return loader.getModContainer(modId)
            .map(container -> container.getMetadata().getVersion().getFriendlyString());
    }

    @Override
    public Path configDirectory() {
        return loader.getConfigDir();
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return loader.isDevelopmentEnvironment();
    }

    @Override
    public Map<String, String> loadedModVersions() {
        LinkedHashMap<String, String> versions = new LinkedHashMap<>();
        loader.getAllMods().stream()
            .sorted((left, right) -> left.getMetadata().getId().compareTo(right.getMetadata().getId()))
            .forEach(container -> versions.put(
                container.getMetadata().getId(),
                container.getMetadata().getVersion().getFriendlyString()
            ));
        return Map.copyOf(versions);
    }
}
