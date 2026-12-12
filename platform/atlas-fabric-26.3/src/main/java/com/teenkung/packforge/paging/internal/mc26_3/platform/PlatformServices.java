package com.teenkung.packforge.paging.internal.mc26_3.platform;

import java.util.Objects;

public record PlatformServices(
    PlatformEnvironment environment,
    ClientPlatformHooks clientHooks
) {

    public PlatformServices {
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(clientHooks, "clientHooks");
    }
}
