package dev.rewind.core.audio;

/**
 * Push-to-talk gate with release tail (Q36 / config pttReleaseTailMs).
 * While the hotkey is up, samples are swallowed (not zeroed) so the track
 * never contains dead air gaps; the release tail keeps the last
 * {@code releaseTailMs} of speech after key-up.
 */
public final class PttGate {

    private final long releaseTailUs;
    private boolean keyDown;
    private long tailRemainingUs;

    public PttGate(long releaseTailMs) {
        this.releaseTailUs = Math.max(0, releaseTailMs) * 1000L;
    }

    public void onKeyDown() {
        keyDown = true;
        tailRemainingUs = releaseTailUs;
    }

    public void onKeyUp() {
        keyDown = false;
    }

    public boolean isKeyDown() {
        return keyDown;
    }

    /** Should the given chunk (duration in us) be recorded? Advances the tail timer. */
    public boolean shouldRecord(long chunkDurationUs) {
        if (keyDown) {
            return true;
        }
        if (tailRemainingUs > 0) {
            tailRemainingUs -= chunkDurationUs;
            return true;
        }
        return false;
    }

    public long tailRemainingUs() {
        return tailRemainingUs;
    }
}
