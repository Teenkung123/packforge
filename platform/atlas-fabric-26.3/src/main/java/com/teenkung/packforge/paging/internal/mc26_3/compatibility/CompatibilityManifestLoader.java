package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class CompatibilityManifestLoader {

    private static final String RESOURCE = "/packforge.paging.compatibility-manifest.json";

    private CompatibilityManifestLoader() {
    }

    public static CompatibilityManifest load() {
        try (InputStream input = CompatibilityManifestLoader.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Missing embedded compatibility manifest");
            }
            CompatibilityManifest manifest = new Gson().fromJson(
                new InputStreamReader(input, StandardCharsets.UTF_8),
                CompatibilityManifest.class
            );
            if (manifest == null || manifest.schemaVersion() != 1) {
                throw new IllegalStateException("Unsupported compatibility manifest schema");
            }
            return manifest;
        } catch (IOException failure) {
            throw new IllegalStateException("Could not read compatibility manifest", failure);
        }
    }
}
