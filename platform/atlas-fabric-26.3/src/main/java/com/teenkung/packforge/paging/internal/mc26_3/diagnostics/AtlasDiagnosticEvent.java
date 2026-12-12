package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import java.time.Instant;
import java.util.Objects;

public record AtlasDiagnosticEvent(
        Instant timestamp,
        Severity severity,
        String family,
        long generation,
        String code,
        String message
) {
    public AtlasDiagnosticEvent {
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }

    public static AtlasDiagnosticEvent info(String family, long generation, String code, String message) {
        return new AtlasDiagnosticEvent(Instant.now(), Severity.INFO, family, generation, code, message);
    }

    public static AtlasDiagnosticEvent error(String family, long generation, String code, String message) {
        return new AtlasDiagnosticEvent(Instant.now(), Severity.ERROR, family, generation, code, message);
    }

    public enum Severity {
        INFO,
        WARNING,
        ERROR
    }
}
