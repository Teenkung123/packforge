package com.teenkung.packforge.paging.internal.api;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Loader-neutral namespaced resource identifier.
 */
public record ResourceKey(String namespace, String path) implements Comparable<ResourceKey> {

    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9/._-]+");

    public ResourceKey {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!NAMESPACE.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid resource namespace: " + namespace);
        }
        if (!PATH.matcher(path).matches()) {
            throw new IllegalArgumentException("Invalid resource path: " + path);
        }
    }

    public static ResourceKey parse(String value) {
        Objects.requireNonNull(value, "value");
        int separator = value.indexOf(':');
        return separator < 0
                ? new ResourceKey("minecraft", value)
                : new ResourceKey(value.substring(0, separator), value.substring(separator + 1));
    }

    @Override
    public int compareTo(ResourceKey other) {
        return toString().compareTo(other.toString());
    }

    @Override
    public String toString() {
        return namespace + ':' + path;
    }
}
