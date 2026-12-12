package com.teenkung.packforge.paging.internal.mc26_3.atlas;

public enum ReloadPhase {
    CREATED,
    INTERCEPTING,
    DECODING,
    PLANNING,
    READY_FOR_UPLOAD,
    UPLOADING,
    READY_TO_COMMIT,
    COMMITTING,
    WAITING_FOR_BACKEND,
    COMMITTED,
    NOOP,
    FAILED,
    CLOSED
}
