package dev.rewind.core.timeline;

/**
 * Collapses scrubbing bursts into a single seek (TC-F1-M5A-02): 100 drag
 * events inside 300 ms land exactly on the final timestamp.
 */
public final class SeekDebouncer {

    private final long windowUs;
    private long firstEventUs = -1;
    private long lastTargetUs = -1;
    private long eventsSeen;

    public SeekDebouncer(long windowUs) {
        this.windowUs = Math.max(1_000, windowUs);
    }

    public static SeekDebouncer withDefaults() {
        return new SeekDebouncer(300_000L); // 300 ms
    }

    /**
     * Feed a scrub event; returns the seek target when the window closes
     * (last event of the burst), or -1 while coalescing.
     */
    public long onScrub(long nowUs, long targetUs) {
        eventsSeen++;
        lastTargetUs = targetUs;
        if (firstEventUs < 0) {
            firstEventUs = nowUs;
            return -1;
        }
        if (nowUs - firstEventUs >= windowUs) {
            firstEventUs = -1;
            return lastTargetUs;
        }
        return -1;
    }

    /** Force-flush (e.g., pointer released): returns the pending target or -1. */
    public long flush() {
        firstEventUs = -1;
        long t = lastTargetUs;
        lastTargetUs = -1;
        return t;
    }

    public long eventsSeen() {
        return eventsSeen;
    }
}
