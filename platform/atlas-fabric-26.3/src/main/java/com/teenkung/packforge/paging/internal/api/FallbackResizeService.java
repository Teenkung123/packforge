package com.teenkung.packforge.paging.internal.api;

/**
 * Optional animation-aware sprite scaler SPI. Loader modules discover implementations
 * through their native entrypoint/service mechanism and register them with the API.
 */
public interface FallbackResizeService {

    String providerId();

    int priority();

    boolean supports(ResizeRequest request);

    ResizeResult resize(ResizeRequest request) throws Exception;
}
