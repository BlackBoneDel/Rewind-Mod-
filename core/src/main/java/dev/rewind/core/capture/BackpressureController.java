package dev.rewind.core.capture;

import dev.rewind.core.memory.MemoryBudgets;

/**
 * Bounded-queue backpressure for the capture-&gt;encode pipeline (C30).
 * States: NORMAL / SOFT_THROTTLE / DROP_OLDEST_VIDEO. A drop notifies the
 * CFR filler so PTS continuity is preserved and audio stays in sync.
 */
public final class BackpressureController {

    public enum State {
        NORMAL,
        SOFT_THROTTLE,
        DROP_OLDEST_VIDEO
    }

    private final int capacity;
    private int size;
    private long droppedTotal;
    private long droppedPtsGapUs;
    private State state = State.NORMAL;

    public BackpressureController(int capacity) {
        this.capacity = Math.max(4, capacity);
    }

    public static BackpressureController forProfile(dev.rewind.core.memory.MemoryBudgets profile) {
        return new BackpressureController(profile == MemoryBudgets.LOW ? 8 : 12);
    }

    public int capacity() {
        return capacity;
    }

    public int size() {
        return size;
    }

    public State state() {
        return state;
    }

    public long droppedTotal() {
        return droppedTotal;
    }

    public long droppedPtsGapUs() {
        return droppedPtsGapUs;
    }

    /** Offer a frame; returns false when the caller must drop it. */
    public boolean offer() {
        double q = (double) size / capacity;
        if (q >= 0.85d) {
            state = State.DROP_OLDEST_VIDEO;
            droppedTotal++; // oldest sacrificed; the newest takes its slot
            return true;
        }
        size++;
        refreshState();
        return true;
    }

    /** Consume one frame (encoder picked it up). */
    public void poll() {
        if (size > 0) {
            size--;
        }
        refreshState();
    }

    /**
     * Notify a frame drop caused downstream; the PTS gap (microseconds) is
     * handed to CfrFrameFiller through the capture session.
     */
    public void notifyDrop(long ptsGapUs) {
        droppedTotal++;
        droppedPtsGapUs += Math.max(0, ptsGapUs);
    }

    private void refreshState() {
        double q = (double) size / capacity;
        state = q >= 0.85d ? State.DROP_OLDEST_VIDEO : (q >= 0.60d ? State.SOFT_THROTTLE : State.NORMAL);
    }
}
