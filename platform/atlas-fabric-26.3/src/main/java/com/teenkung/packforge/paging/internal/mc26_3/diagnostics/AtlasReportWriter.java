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
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class AtlasReportWriter {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .registerTypeAdapter(
                    Instant.class,
                    (com.google.gson.JsonSerializer<Instant>) (value, type, context) ->
                            new JsonPrimitive(value.toString())
            )
            .create();
    private static final DateTimeFormatter FILE_TIME =
            DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss").withZone(ZoneOffset.UTC);

    public Path write(Path gameDirectory, AtlasDiagnosticReport report) throws IOException {
        Objects.requireNonNull(gameDirectory, "gameDirectory");
        Objects.requireNonNull(report, "report");
        Path directory = gameDirectory.resolve("logs").resolve("resourcepackunbounded");
        Files.createDirectories(directory);
        String filename = "atlas-report-" + FILE_TIME.format(report.generatedAt())
                + "-session-" + report.session().sessionId()
                + "-reload-" + report.attempt().externalReloadId()
                + "-attempt-" + report.attempt().attemptId() + ".json";
        Path target = directory.resolve(filename);
        Path temporary = Files.createTempFile(directory, filename, ".tmp");
        boolean moved = false;
        try {
            Files.writeString(temporary, GSON.toJson(report), StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
            return target;
        } finally {
            if (!moved) {
                Files.deleteIfExists(temporary);
            }
        }
    }
}
