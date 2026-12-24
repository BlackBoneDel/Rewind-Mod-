package dev.rewind.core.audio;

/**
 * Master A/V sync clock (C20, M1.3). Maps wall-clock microseconds to a
 * monotonic recording timeline, applying the skew estimate produced by
 * {@link ClockSkewEstimator}. All capture threads (video pacer, game audio,
 * microphone) stamp their data through this single clock.
 */
public final class AvSyncClock {

    private final long startUs;
    private volatile double skewRatio = 1.0d; // audio-samples-vs-wallclock ratio estimate

    public AvSyncClock(long startUs) {
        this.startUs = startUs;
    }

    /** Recording-timeline position for a wall clock instant. */
    public long timelineUs(long wallUs) {
        return Math.max(0, wallUs - startUs);
    }

    /** Audio stream position corrected by the estimated clock skew. */
    public long audioTimelineUs(long wallUs, long audioSamples, double sampleRate) {
        long base = timelineUs(wallUs);
        if (sampleRate <= 0) {
            return base;
        }
        long sampleUs = (long) (audioSamples / sampleRate * 1_000_000.0d);
        // skew correction: a device producing more samples per wall second
        // over-estimates elapsed time; divide by the observed ratio
        return (long) (sampleUs / skewRatio);
    }

    /** Current skew ratio (1.0 == perfectly matched sample clocks). */
    public double skewRatio() {
        return skewRatio;
    }

    /** Update the skew estimate (thread-safe, from the estimator). */
    public void setSkewRatio(double ratio) {
        if (!Double.isNaN(ratio) && !Double.isInfinite(ratio) && ratio > 0.5 && ratio < 1.5) {
            this.skewRatio = ratio;
        }
    }

    public long startUs() {
        return startUs;
    }
}
