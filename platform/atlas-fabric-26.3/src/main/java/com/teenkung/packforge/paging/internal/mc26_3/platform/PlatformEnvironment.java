package com.teenkung.packforge.paging.internal.mc26_3.platform;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

public interface PlatformEnvironment {

    boolean isModLoaded(String modId);

    Optional<String> modVersion(String modId);

    Path configDirectory();

    boolean isDevelopmentEnvironment();

    Map<String, String> loadedModVersions();
}
