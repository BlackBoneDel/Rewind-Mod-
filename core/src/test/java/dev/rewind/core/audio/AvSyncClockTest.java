package dev.rewind.core.audio;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** AvSyncClock mapping sanity. */
public final class AvSyncClockTest implements Case {
    @Override
    public void run() {
        AvSyncClock c = new AvSyncClock(1_000_000L);
        Mini.eqLong(0L, c.timelineUs(1_000_000L), "start maps to 0");
        Mini.eqLong(500_000L, c.timelineUs(1_500_000L), "500 ms mapping");
        Mini.eqLong(0L, c.timelineUs(0L), "pre-start clamps to 0");

        // audio timeline from samples
        Mini.near(1_000_000.0d, c.audioTimelineUs(2_000_000L, 48_000, 48_000), 1.0d,
                "48000 samples @48k = 1 s");
        Mini.near(1_000_000.0d, c.audioTimelineUs(2_000_000L, 44_100, 44_100), 1.0d,
                "44100 samples @44.1k = 1 s");
        Mini.eqLong(1_000_000L, c.audioTimelineUs(2_000_000L, 48_000, 0),
                "invalid rate falls back to wall timeline");
        c.setSkewRatio(1.1d); // device overshoots 10%
        Mini.near(909_090.0d, c.audioTimelineUs(2_000_000L, 50_000, 50_000), 10.0d,
                "skew ratio divides the sample-derived duration");

        // skew adoption bounds
        c.setSkewRatio(1.0001);
        Mini.near(1.0001, c.skewRatio(), 0.00001, "ratio adopted");
        c.setSkewRatio(Double.NaN);
        Mini.near(1.0001, c.skewRatio(), 0.00001, "NaN rejected");
        c.setSkewRatio(9.9);
        Mini.near(1.0001, c.skewRatio(), 0.00001, "absurd ratio rejected");
        c.setSkewRatio(-3);
        Mini.near(1.0001, c.skewRatio(), 0.00001, "negative rejected");
    }
}
