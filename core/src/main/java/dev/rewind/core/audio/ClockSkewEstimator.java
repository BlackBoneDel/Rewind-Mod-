package dev.rewind.core.audio;

/**
 * EMA-based clock skew estimator (C20, TC-F1-M3-03):
 * <pre>
 *   r_t = alpha * (dSamples / (dWall_s * Fs)) + (1 - alpha) * r_(t-1)
 * </pre>
 * Compensates hardware drift (typically ±80 ppm) inside a 30 s window. When
 * |r - 1| &gt; 20 ppm the consumer applies inaudible micro-resampling; lag
 * spikes &gt; driftThresholdMs trigger a hard resync with a 2 ms crossfade.
 */
public final class ClockSkewEstimator {

    private final double alpha;
    private final double driftThresholdMs;
    private double ratio = 1.0d;
    private boolean primed;
    private long lastWallUs = -1;
    private long lastSamples = -1;

    public ClockSkewEstimator(double alpha, double driftThresholdMs) {
        this.alpha = Math.min(0.5d, Math.max(0.01d, alpha));
        this.driftThresholdMs = driftThresholdMs;
    }

    public static ClockSkewEstimator withDefaults() {
        // 30 s window at ~1 Hz updates => alpha ~= 0.033
        return new ClockSkewEstimator(1.0d / 30.0d, 25.0d);
    }

    public double ratio() {
        return ratio;
    }

    public boolean isPrimed() {
        return primed;
    }

    /**
     * Feed one observation: wall-clock delta (us) and sample delta since the
     * previous call, with the device sample rate. Returns the new ratio.
     */
    public double observe(long wallUs, long samplesSinceStart, double sampleRate) {
        if (sampleRate <= 0) {
            return ratio;
        }
        if (lastWallUs < 0 || lastSamples < 0) {
            lastWallUs = wallUs;
            lastSamples = samplesSinceStart;
            primed = true;
            return ratio;
        }
        long dWall = wallUs - lastWallUs;
        long dSamples = samplesSinceStart - lastSamples;
        if (dWall <= 0 || dSamples < 0) {
            return ratio; // wall clock went backwards or stale observation
        }
        double instantaneous = (dSamples / (double) dWall) * 1_000_000.0d / sampleRate;
        // clamp absurd jumps (device hotplug, resampler resets)
        if (instantaneous > 0.9 && instantaneous < 1.1) {
            ratio = alpha * instantaneous + (1.0d - alpha) * ratio;
        }
        lastWallUs = wallUs;
        lastSamples = samplesSinceStart;
        return ratio;
    }

    /** True when the accumulated drift crosses the hard resync threshold. */
    public boolean needsHardResync(long audioUs, long videoUs) {
        long diff = Math.abs(audioUs - videoUs);
        return diff > (long) (driftThresholdMs * 1000.0d);
    }

    /** Deviation from nominal sample clock in ppm. */
    public double deviationPpm() {
        return (ratio - 1.0d) * 1_000_000.0d;
    }

    /** True when micro-resampling (inaudible) should be engaged (> 20 ppm). */
    public boolean needsMicroResampling() {
        return Math.abs(deviationPpm()) > 20.0d;
    }
}
