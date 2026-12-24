package dev.rewind.core.capture;

import java.util.ArrayList;
import java.util.List;

/**
 * Constant-frame-rate gap filler (C30). Every PTS hole caused by renderer
 * hiccups or backpressure drops is patched by duplicating the last valid
 * frame so that video duration == audio duration to within one frame
 * (TC-F2-M2-01).
 */
public final class CfrFrameFiller {

    /** A scheduled output slot: either the live frame or a duplicate. */
    public record Slot(long ptsUs, long sourceFrameId, boolean duplicate) {
    }

    private long duplicated;

    public long duplicated() {
        return duplicated;
    }

    public Slot duplicate(long sourceFrameId, long ptsUs) {
        duplicated++;
        return new Slot(ptsUs, sourceFrameId, true);
    }

    public Slot live(long sourceFrameId, long ptsUs) {
        return new Slot(ptsUs, sourceFrameId, false);
    }

    /**
     * Rebuild a continuous PTS chain: input is a list of observed slots with
     * possible holes; returns a full list without gaps, re-timestamping
     * duplicates at {@code frameIntervalUs}. Max output size is bounded.
     */
    public List<Slot> normalize(List<Slot> observed, long frameIntervalUs, long lastValidFrameId) {
        List<Slot> out = new ArrayList<>();
        if (observed.isEmpty()) {
            return out;
        }
        long expected = observed.get(0).ptsUs();
        for (Slot s : observed) {
            while (s.ptsUs() - expected >= frameIntervalUs && out.size() < 240) {
                out.add(duplicate(lastValidFrameId, expected));
                expected += frameIntervalUs;
            }
            out.add(new Slot(expected, s.sourceFrameId(), s.duplicate()));
            expected += frameIntervalUs;
        }
        return out;
    }
}
