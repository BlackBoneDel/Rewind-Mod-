package dev.rewind.core.capture;

import dev.rewind.core.util.FakeMonotonicClock;

/**
 * CFR pacing layer (C30, TC-F1-M2-01). Consumers push frames at whatever
 * cadence the game renders; the pacer emits frames at the recording target
 * FPS, asking {@link CfrFrameFiller} to duplicate the last valid frame on
 * gaps, so audio duration stays exactly in sync with video duration.
 *
 * Pure time-domain logic: no GL, no threads, fully deterministic under a
 * {@link FakeMonotonicClock}.
 */
public final class FramePacer {

    private final double targetFps;
    private final double frameIntervalUs;
    private final CfrFrameFiller filler;
    private long nextEmitUs;
    private long lastFrameId = -1;
    private long emitted;

    public FramePacer(double targetFps, CfrFrameFiller filler, long startUs) {
        if (targetFps <= 0) {
            throw new IllegalArgumentException("targetFps must be > 0");
        }
        this.targetFps = targetFps;
        this.frameIntervalUs = 1_000_000.0d / targetFps;
        this.filler = filler == null ? new CfrFrameFiller() : filler;
        this.nextEmitUs = startUs;
    }

    public double targetFps() {
        return targetFps;
    }

    public long emittedFrames() {
        return emitted;
    }

    public long duplicatedFrames() {
        return filler.duplicated();
    }

    /**
     * Register a freshly captured frame at wall-clock {@code nowUs}. Returns
     * the number of output slots that must be filled for this input frame
     * (usually 1; &gt;1 when the renderer ran below target FPS, 0 when the
     * frame arrives too early and will simply replace the pending one).
     */
    public int onFrame(long frameId, long nowUs) {
        if (frameId == lastFrameId) {
            return 0; // duplicated renderer frame, nothing to schedule
        }
        lastFrameId = frameId;
        int slots = 0;
        // If we're more than one interval late, the extra catch-up slots are
        // duplicates of this frame (CFR keeps duration == audio duration).
        while (nextEmitUs + (long) frameIntervalUs <= nowUs) {
            slots++;
            nextEmitUs += frameIntervalUs;
        }
        if (slots == 0) {
            // Frame arrived early; it will be consumed at the next due slot.
            slots = 1;
        }
        for (int i = 1; i < slots; i++) {
            filler.duplicate(frameId, nextEmitUs - (long) frameIntervalUs * (slots - i));
        }
        emitted += slots;
        return slots;
    }

    /**
     * Drain overdue output slots when the caller's render loop is late,
     * producing duplicate slots via {@link CfrFrameFiller}.
     */
    public java.util.List<CfrFrameFiller.Slot> drainOverdue(long nowUs, long lastValidFrameId) {
        java.util.List<CfrFrameFiller.Slot> out = new java.util.ArrayList<>();
        while (nextEmitUs + (long) frameIntervalUs <= nowUs && out.size() < 240) {
            out.add(filler.duplicate(lastValidFrameId, nextEmitUs));
            nextEmitUs += frameIntervalUs;
            emitted++;
        }
        return out;
    }

    public long nextEmitUs() {
        return nextEmitUs;
    }
}
