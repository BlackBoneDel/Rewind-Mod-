package dev.rewind.core.audio;

/**
 * Corrects the 500–900 ms startup jitter of Windows DirectShow / some Linux
 * capture stacks (C18, TC-F1-M3-01). The first audio chunk's wall timestamp
 * is shifted so its samples align with the A/V timeline from t=0.
 */
public final class MicStartupJitterCompensator {

    private final long maxCompensationUs;
    private boolean firstChunk = true;
    private long offsetUs;

    public MicStartupJitterCompensator(long maxCompensationUs) {
        this.maxCompensationUs = Math.max(0, maxCompensationUs);
    }

    public static MicStartupJitterCompensator withDefaults() {
        // DirectShow worst case observed ~923 ms; cap at 1 s.
        return new MicStartupJitterCompensator(1_000_000L);
    }

    /**
     * Report that the first chunk arrived {@code arrivalDelayUs} after capture
     * start (measured against the A/V clock). Subsequent calls are ignored:
     * the offset is fixed once, at startup.
     */
    public void onFirstChunkDelay(long arrivalDelayUs) {
        if (firstChunk) {
            firstChunk = false;
            offsetUs = Math.min(Math.max(0, arrivalDelayUs), maxCompensationUs);
        }
    }

    /** Corrected stream timestamp for a raw captured timestamp. */
    public long correct(long rawStreamUs) {
        return Math.max(0, rawStreamUs - offsetUs);
    }

    /** Active compensation in microseconds. */
    public long compensationUs() {
        return offsetUs;
    }

    public boolean armed() {
        return firstChunk;
    }

    /** Residual error after correction, for the test's &lt; 5 ms assertion. */
    public static long residualErrorUs(long trueJitterUs, long appliedUs) {
        return Math.abs(trueJitterUs - appliedUs);
    }
}
