package com.teenkung.packforge.paging.internal.core.policy;

import com.teenkung.packforge.paging.internal.api.FallbackResizeService;
import com.teenkung.packforge.paging.internal.api.ResizeRequest;
import com.teenkung.packforge.paging.internal.api.ResizeResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Selects, validates, and safely falls back from optional companion providers.
 */
public final class FallbackServiceSelector {

    private final List<FallbackResizeService> providers;
    private final FallbackResizeService internalService;
    private final boolean preferPackForge;
    private final BiConsumer<String, Exception> failureReporter;
    private final Set<String> reportedFailures = new HashSet<>();

    public FallbackServiceSelector(
            List<FallbackResizeService> providers,
            FallbackResizeService internalService,
            boolean preferPackForge,
            BiConsumer<String, Exception> failureReporter
    ) {
        this.providers = new ArrayList<>(List.copyOf(providers));
        this.internalService = Objects.requireNonNull(internalService, "internalService");
        this.preferPackForge = preferPackForge;
        this.failureReporter = Objects.requireNonNull(failureReporter, "failureReporter");
    }

    public ResizeResult resize(ResizeRequest request) throws Exception {
        Objects.requireNonNull(request, "request");
        List<FallbackResizeService> ordered = providers.stream()
                .filter(provider -> provider.supports(request))
                .sorted(providerComparator())
                .toList();
        for (FallbackResizeService provider : ordered) {
            try {
                ResizeResult result = provider.resize(request);
                validate(request, result);
                return result;
            } catch (Exception exception) {
                reportOnce(provider.providerId(), exception);
            }
        }
        ResizeResult result = internalService.resize(request);
        validate(request, result);
        return result;
    }

    private Comparator<FallbackResizeService> providerComparator() {
        return Comparator
                .comparing((FallbackResizeService provider) ->
                        preferPackForge && provider.providerId().equals("packforge")).reversed()
                .thenComparing(Comparator.comparingInt(FallbackResizeService::priority).reversed())
                .thenComparing(FallbackResizeService::providerId);
    }

    private void reportOnce(String providerId, Exception exception) {
        if (reportedFailures.add(providerId)) {
            failureReporter.accept(providerId, exception);
        }
    }

    public static void validate(ResizeRequest request, ResizeResult result) {
        Objects.requireNonNull(result, "Fallback provider returned null");
        if (!request.sprite().equals(result.sprite())
                || result.sheetWidth() != request.targetSheetWidth()
                || result.sheetHeight() != request.targetSheetHeight()) {
            throw new IllegalArgumentException("Fallback provider returned the wrong sprite or dimensions");
        }
        int divisor = request.scaleDivisor();
        if (divisor <= 0
                || result.frameWidth() != request.frameWidth() / divisor
                || result.frameHeight() != request.frameHeight() / divisor) {
            throw new IllegalArgumentException("Fallback provider did not preserve the frame grid");
        }
        if (!result.animationFrames().equals(request.animationFrames())
                || result.interpolatedFrames() != request.interpolatedFrames()
                || !result.metadata().equals(request.metadata())) {
            throw new IllegalArgumentException("Fallback provider did not preserve animation metadata");
        }
    }
}
