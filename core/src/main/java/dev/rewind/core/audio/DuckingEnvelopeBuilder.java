package dev.rewind.core.audio;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a sidechain-ducking envelope: game audio drops by duckDb (default
 * -6 dB) while the microphone is active (Q38, TC-F4-M1-03). Output is a list
 * of (startUs, endUs, gainLinear) segments with no NaN and clamped gain.
 */
public final class DuckingEnvelopeBuilder {

    public record Segment(long startUs, long endUs, double gainLinear) {
        public double db() {
            return 20.0d * Math.log10(Math.max(1e-9, gainLinear));
        }
    }

    private DuckingEnvelopeBuilder() {
    }

    /** -6 dB as a linear gain factor. */
    public static double duckGain(int duckDb) {
        return Math.pow(10.0d, duckDb / 20.0d);
    }

    /**
     * @param micSegmentsUs alternating speech windows [start, end)
     * @param attackMs     ramp-in time
     * @param releaseMs    ramp-out time
     */
    public static List<Segment> build(List<long[]> micSegmentsUs, int duckDb,
                                      double attackMs, double releaseMs) {
        double gain = duckGain(duckDb);
        List<Segment> out = new ArrayList<>();
        if (micSegmentsUs == null) {
            return out;
        }
        long attackUs = (long) (attackMs * 1000);
        long releaseUs = (long) (releaseMs * 1000);
        for (long[] seg : micSegmentsUs) {
            if (seg == null || seg.length < 2 || seg[1] <= seg[0]) {
                continue;
            }
            long start = seg[0];
            long end = seg[1];
            if (attackUs > 0 && end - start > attackUs) {
                out.add(new Segment(start, start + attackUs, gain));
                start += attackUs;
            }
            if (releaseUs > 0 && end - start > releaseUs) {
                out.add(new Segment(start, end - releaseUs, gain));
                out.add(new Segment(end - releaseUs, end, gain));
            } else {
                out.add(new Segment(start, end, gain));
            }
        }
        return out;
    }

    /** Sanity: no NaN/Infinite gains, all gains in (0, 1]. */
    public static boolean isValid(List<Segment> segments) {
        for (Segment s : segments) {
            if (Double.isNaN(s.gainLinear()) || Double.isInfinite(s.gainLinear())
                    || s.gainLinear() <= 0 || s.gainLinear() > 1.0d) {
                return false;
            }
        }
        return true;
    }
}
