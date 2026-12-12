package com.teenkung.packforge.client.config;

/** Registered during client initialization by the version-specific terrain adapter. */
public final class AtlasPagingAvailability {
    private static boolean available;
    private static boolean active;
    public static void register(boolean supported, boolean enabled) {
        available = supported;
        active = supported && enabled;
    }
    public static boolean active() { return active; }
    public static boolean available() { return available; }
    private AtlasPagingAvailability() {}
}
