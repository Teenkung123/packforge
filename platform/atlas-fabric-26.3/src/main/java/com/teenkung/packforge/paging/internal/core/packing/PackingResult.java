package com.teenkung.packforge.paging.internal.core.packing;

import com.teenkung.packforge.paging.internal.api.ResourceKey;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class PackingResult {

    private final List<PageLayout> pages;
    private final Map<ResourceKey, Placement> placements;
    private final String failure;
    private final String attemptId;

    private PackingResult(List<PageLayout> pages, String failure, String attemptId) {
        this.pages = List.copyOf(pages);
        this.failure = failure;
        this.attemptId = Objects.requireNonNull(attemptId, "attemptId");
        Map<ResourceKey, Placement> indexed = new LinkedHashMap<>();
        for (PageLayout page : pages) {
            for (Placement placement : page.placements()) {
                if (indexed.put(placement.id(), placement) != null) {
                    throw new IllegalArgumentException("Duplicate placement: " + placement.id());
                }
            }
        }
        this.placements = Map.copyOf(indexed);
    }

    public static PackingResult success(List<PageLayout> pages, String attemptId) {
        if (pages.isEmpty()) {
            throw new IllegalArgumentException("A successful packing result needs at least one page");
        }
        return new PackingResult(pages, null, attemptId);
    }

    public static PackingResult failure(String message, String attemptId) {
        Objects.requireNonNull(message, "message");
        if (message.isBlank()) {
            throw new IllegalArgumentException("Failure message must not be blank");
        }
        return new PackingResult(List.of(), message, attemptId);
    }

    public boolean successful() {
        return failure == null;
    }

    public List<PageLayout> pages() {
        return pages;
    }

    public Map<ResourceKey, Placement> placements() {
        return placements;
    }

    public Optional<String> failure() {
        return Optional.ofNullable(failure);
    }

    public String attemptId() {
        return attemptId;
    }

    public int pageCount() {
        return pages.size();
    }

    public long allocatedTexelArea() {
        return pages.stream().mapToLong(PageLayout::texelArea).sum();
    }

    public int maximumPageDimension() {
        return pages.stream().mapToInt(page -> Math.max(page.width(), page.height())).max().orElse(0);
    }
}
