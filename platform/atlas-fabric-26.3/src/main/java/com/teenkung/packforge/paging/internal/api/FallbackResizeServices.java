package com.teenkung.packforge.paging.internal.api;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.ServiceLoader;

/**
 * Standard Java service-discovery path in addition to loader-native entrypoints.
 *
 * <p>Providers may publish
 * {@code META-INF/services/com.teenkung.packforge.paging.internal.api.FallbackResizeService}.
 */
public final class FallbackResizeServices {

    private FallbackResizeServices() {
    }

    public static List<FallbackResizeService> load(ClassLoader classLoader) {
        Objects.requireNonNull(classLoader, "classLoader");
        return ServiceLoader.load(FallbackResizeService.class, classLoader).stream()
                .map(ServiceLoader.Provider::get)
                .sorted(Comparator.comparingInt(FallbackResizeService::priority).reversed()
                        .thenComparing(FallbackResizeService::providerId))
                .toList();
    }
}
