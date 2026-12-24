package dev.rewind.core.ring;

import dev.rewind.core.config.RwEnums;

/**
 * Guarantees that pressing Shift+R while Shadow Rewind is active NEVER starts
 * a second encode (C27, TC-F2-M1-04): the manual recording either snaps the
 * previous keyframe boundary (SNAP_PREVIOUS_KEYFRAME) or waits for the next
 * one (WAIT_NEXT_KEYFRAME), while the single segment encoder keeps running.
 */
public final class SingleEncodeFanout {

    public enum Strategy {
        SNAP_PREVIOUS_KEYFRAME,
        WAIT_NEXT_KEYFRAME
    }

    private boolean encodeRunning;
    private long lastKeyframeStartUs = -1;
    private double keyframeIntervalSeconds;
    private long pendingWaitStartUs = -1;

    public SingleEncodeFanout(double keyframeIntervalSeconds) {
        this.keyframeIntervalSeconds = Math.max(0.1d, keyframeIntervalSeconds);
    }

    public boolean isEncodeRunning() {
        return encodeRunning;
    }

    public void setEncodeRunning(boolean running) {
        this.encodeRunning = running;
    }

    /** Called by the segment writer on every new keyframe boundary. */
    public void onKeyframeBoundary(long boundaryStartUs) {
        lastKeyframeStartUs = boundaryStartUs;
    }

    /**
     * Resolve a manual start over an active shadow ring.
     * @param nowUs wall time of the START press
     * @return recording start timestamp (us) — the boundary the encode uses
     */
    public long resolveManualStart(RwEnums.ManualStartOverShadow strategy, long nowUs) {
        if (strategy == RwEnums.ManualStartOverShadow.SNAP_PREVIOUS_KEYFRAME) {
            return lastKeyframeStartUs >= 0 ? lastKeyframeStartUs : nowUs;
        }
        pendingWaitStartUs = nowUs;
        return nextKeyframeBoundaryAfter(nowUs);
    }

    private long nextKeyframeBoundaryAfter(long nowUs) {
        long intervalUs = (long) (keyframeIntervalSeconds * 1_000_000.0d);
        if (lastKeyframeStartUs < 0) {
            return nowUs;
        }
        long k = (nowUs - lastKeyframeStartUs) / intervalUs + 1;
        return lastKeyframeStartUs + k * intervalUs;
    }

    /** For WAIT_NEXT_KEYFRAME: has the waited boundary arrived? */
    public boolean pendingWaitSatisfied(long nowUs) {
        if (pendingWaitStartUs < 0) {
            return true;
        }
        return lastKeyframeStartUs >= pendingWaitStartUs;
    }

    public long pendingWaitStartUs() {
        return pendingWaitStartUs;
    }

    public void clearPendingWait() {
        pendingWaitStartUs = -1;
    }
}
