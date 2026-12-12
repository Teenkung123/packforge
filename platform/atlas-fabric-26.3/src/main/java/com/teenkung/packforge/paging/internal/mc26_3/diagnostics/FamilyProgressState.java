package com.teenkung.packforge.paging.internal.mc26_3.diagnostics;

import com.teenkung.packforge.paging.internal.mc26_3.atlas.AtlasFamily;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.FamilyInterceptionRecord;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.PagedAtlasMetrics;
import com.teenkung.packforge.paging.internal.mc26_3.atlas.PagedAtlasPlan;

/** Mutable attempt-local accumulator. Only immutable snapshots leave the reload context. */
public final class FamilyProgressState {
    private final AtlasFamily family;
    private long sourceListStartedNanos;
    private long sourceListCompletedNanos;
    private long sourceLoaderCount;
    private long decodeScheduledCount;
    private long decodeCompletedCount;
    private long decodeNullCount;
    private long decodeFailedCount;
    private long decodeBatchCount;
    private long decodedSpriteCount;
    private long uniqueSpriteCount;
    private long rawFramePixelArea;
    private long slotArea;
    private long pinnedSpriteCount;
    private long pinnedSlotArea;
    private int selectedMipLevel;
    private int anisotropyBit;
    private String algorithmSelected = "";
    private long coherenceUnitCount;
    private long eligibleScaleStepCount;
    private int plannerRound;
    private int packingPageCount;
    private long packingAttemptCount;
    private long packingUsedArea;
    private long packingAllocatedArea;
    private long estimatedBytes;
    private long selectedScaleStepCount;
    private long scaleOperationCount;
    private long scaleDurationNanos;
    private long physicalPlanDurationNanos;
    private long mipGenerationDurationNanos;
    private int uploadPageIndex;
    private int uploadPageCount;
    private long uploadBytes;
    private long uploadDurationNanos;
    private long uploadStartedNanos;
    private long commitDurationNanos;
    private long backendStageDurationNanos;
    private long backendActivationDurationNanos;

    public FamilyProgressState(AtlasFamily family) {
        this.family = family;
    }

    public synchronized void sourceListStarted() {
        sourceListStartedNanos = System.nanoTime();
    }

    public synchronized void sourceListCompleted(int loaderCount) {
        sourceListCompletedNanos = System.nanoTime();
        sourceLoaderCount = loaderCount;
        decodeScheduledCount = loaderCount;
    }

    public synchronized void decodeBatchCompleted(
            int completedBatches,
            int completedItems,
            int totalItems
    ) {
        decodeBatchCount = completedBatches;
        decodeCompletedCount = completedItems;
        decodeScheduledCount = totalItems;
    }

    public synchronized void decodeCompleted(int decodedCount) {
        decodedSpriteCount = decodedCount;
        uniqueSpriteCount = decodedCount;
        decodeNullCount = Math.max(0L, decodeScheduledCount - decodeCompletedCount);
    }

    public synchronized void decodeFailed() {
        decodeFailedCount++;
    }

    public synchronized void planningStarted() {
        plannerRound = 1;
        algorithmSelected = "bounded-batch-select+shelf";
    }

    public synchronized void planned(PagedAtlasPlan plan) {
        PagedAtlasMetrics metrics = plan.metrics();
        rawFramePixelArea = metrics.rawFramePixelArea();
        slotArea = metrics.slotArea();
        pinnedSpriteCount = metrics.pinnedSpriteCount();
        pinnedSlotArea = metrics.pinnedSlotArea();
        selectedMipLevel = plan.quality().mipLevel();
        anisotropyBit = plan.quality().anisotropyBit();
        coherenceUnitCount = metrics.coherenceUnitCount();
        eligibleScaleStepCount = metrics.eligibleScaleStepCount();
        packingPageCount = plan.pages().size();
        packingAttemptCount = metrics.packingAttemptCount();
        packingUsedArea = metrics.packingUsedArea();
        packingAllocatedArea = metrics.packingAllocatedArea();
        estimatedBytes = plan.estimatedBytes();
        selectedScaleStepCount = metrics.selectedScaleStepCount();
        scaleOperationCount = metrics.scaleOperationCount();
        scaleDurationNanos = metrics.scaleDurationNanos();
        physicalPlanDurationNanos = metrics.physicalPlanDurationNanos();
    }

    public synchronized void mipCompleted(long durationNanos) {
        mipGenerationDurationNanos = Math.max(0L, durationNanos);
    }

    public synchronized void uploadStarted(int pageCount) {
        uploadStartedNanos = System.nanoTime();
        uploadPageCount = pageCount;
        uploadPageIndex = 0;
    }

    public synchronized void pageUploaded(int pageIndex, long bytes) {
        uploadPageIndex++;
        uploadBytes += Math.max(0L, bytes);
    }

    public synchronized void uploadCompleted() {
        uploadDurationNanos = uploadStartedNanos == 0L ? 0L : System.nanoTime() - uploadStartedNanos;
    }

    public synchronized void committed(long durationNanos, long backendStageNanos, long backendActivationNanos) {
        commitDurationNanos = Math.max(0L, durationNanos);
        backendStageDurationNanos = Math.max(0L, backendStageNanos);
        backendActivationDurationNanos = Math.max(0L, backendActivationNanos);
    }

    public synchronized FamilyProgressSnapshot snapshot(
            FamilyInterceptionRecord record,
            int plannerMaximumRounds
    ) {
        long sourceDuration = sourceListStartedNanos == 0L || sourceListCompletedNanos == 0L
                ? 0L : sourceListCompletedNanos - sourceListStartedNanos;
        double occupancy = packingAllocatedArea == 0L
                ? 0.0 : (double) packingUsedArea / packingAllocatedArea;
        return new FamilyProgressSnapshot(
                family.id().toString(), record.hookInvocations(), record.status().name(),
                record.observedDefinition() == null ? "" : record.observedDefinition().toString(),
                record.observedTexture() == null ? "" : record.observedTexture().toString(),
                sourceListStartedNanos, sourceListCompletedNanos, sourceDuration,
                sourceLoaderCount, decodeScheduledCount, decodeCompletedCount, decodeNullCount,
                decodeFailedCount, decodeBatchCount, decodedSpriteCount, uniqueSpriteCount, 0,
                rawFramePixelArea, slotArea, pinnedSpriteCount, pinnedSlotArea, 0,
                selectedMipLevel, anisotropyBit, algorithmSelected, coherenceUnitCount,
                eligibleScaleStepCount, plannerRound, plannerMaximumRounds, packingPageCount,
                packingAttemptCount, packingUsedArea, packingAllocatedArea, occupancy, estimatedBytes,
                0, selectedScaleStepCount, "", scaleOperationCount, scaleDurationNanos,
                physicalPlanDurationNanos, mipGenerationDurationNanos, uploadPageIndex,
                uploadPageCount, uploadBytes, uploadDurationNanos, commitDurationNanos,
                backendStageDurationNanos, backendActivationDurationNanos
        );
    }
}
