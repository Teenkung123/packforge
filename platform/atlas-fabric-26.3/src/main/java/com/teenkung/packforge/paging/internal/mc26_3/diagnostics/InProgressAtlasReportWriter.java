package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

/** Small overwrite-in-place report for attempts that have not reached a terminal state. */
public final class InProgressAtlasReportWriter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping()
            .registerTypeAdapter(Instant.class,
                    (com.google.gson.JsonSerializer<Instant>) (value, type, context) -> new JsonPrimitive(value.toString()))
            .create();

    public Path write(Path gameDirectory, AtlasAttemptProgressSnapshot snapshot) throws IOException {
        Path directory = gameDirectory.resolve("logs").resolve("resourcepackunbounded");
        Files.createDirectories(directory);
        Path target = directory.resolve("atlas-in-progress-attempt-" + snapshot.attemptId() + ".json");
        Path temporary = Files.createTempFile(directory, target.getFileName().toString(), ".tmp");
        boolean moved = false;
        try {
            Files.writeString(temporary, GSON.toJson(snapshot), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
            return target;
        } finally {
            if (!moved) Files.deleteIfExists(temporary);
        }
    }

    public void delete(Path gameDirectory, long attemptId) throws IOException {
        Files.deleteIfExists(gameDirectory.resolve("logs").resolve("resourcepackunbounded")
                .resolve("atlas-in-progress-attempt-" + attemptId + ".json"));
    }

    public int quarantineStaleOnStartup(Path gameDirectory, String sessionId) throws IOException {
        Path directory = gameDirectory.resolve("logs").resolve("resourcepackunbounded");
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        Path staleDirectory = directory.resolve("stale").resolve(sessionId);
        int moved = 0;
        try (var files = Files.list(directory)) {
            for (Path source : files.filter(path ->
                    path.getFileName().toString().startsWith("atlas-in-progress-attempt-")
                            && path.getFileName().toString().endsWith(".json")).toList()) {
                Files.createDirectories(staleDirectory);
                Files.move(source, staleDirectory.resolve(source.getFileName()),
                        StandardCopyOption.REPLACE_EXISTING);
                moved++;
            }
        }
        return moved;
    }
}
