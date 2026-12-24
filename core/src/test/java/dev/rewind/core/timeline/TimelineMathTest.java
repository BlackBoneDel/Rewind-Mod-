package dev.rewind.core.timeline;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M5B-01: pixel<->ms<->frame conversions round trip exactly. */
public final class TimelineMathTest implements Case {
    @Override
    public void run() {
        TimelineMath m = new TimelineMath(100.0d); // 100 px per second
        // pixel <-> ms
        Mini.near(1000.0d, m.pixelToMs(100), 0.001d, "100 px = 1000 ms");
        Mini.near(100.0d, m.msToPixel(1000), 0.001d, "1000 ms = 100 px");
        Mini.near(500.0d, m.pixelToMs(m.msToPixel(500)), 0.0001d, "pixel->ms->pixel identity");
        Mini.near(250.0d, m.msToPixel(m.pixelToMs(250)), 0.0001d, "ms->pixel->ms identity");
        Mini.eq(0.0d, m.pixelToMs(-50), "negative clamps to 0");
        Mini.eq(0.0d, m.msToPixel(-5), "negative ms clamps to 0");
        Mini.eq(0.0d, m.pixelToMs(Double.NaN), "NaN safe");

        // frame <-> ms
        Mini.eqLong(60L, TimelineMath.msToFrame(1000, 60), "1000 ms @60fps = frame 60");
        Mini.near(1000.0d, TimelineMath.frameToMs(60, 60), 0.001d, "frame 60 @60fps = 1000 ms");
        Mini.eqLong(3750L, TimelineMath.msToFrame(62_500, 60), "62.5 s -> frame 3750");
        Mini.near(62_500.0d, TimelineMath.frameToMs(3750, 60), 0.001d, "frame 3750 -> 62.5 s");
        Mini.near(500.0d, TimelineMath.snapToFrame(495, 60), 20.0d, "snap to nearest frame");

        // snap
        Mini.eq(1000.0d, TimelineMath.snap(1049, 100, true), "snap on");
        Mini.eq(1049.0d, TimelineMath.snap(1049, 100, false), "snap off");
        Mini.eq(0.0d, TimelineMath.snap(-10, 100, true), "snap clamps");
        Mini.eq(50.0d, TimelineMath.snap(50, 0, true), "zero grid = passthrough");

        // clamp
        Mini.eq(500.0d, TimelineMath.clamp(600, 500), "clamp high");
        Mini.eq(0.0d, TimelineMath.clamp(-1, 500), "clamp low");

        Mini.throwsA(() -> new TimelineMath(0), IllegalArgumentException.class, "zero px/s rejected");
        Mini.throwsA(() -> new TimelineMath(-5), IllegalArgumentException.class, "negative px/s rejected");
        Mini.throwsA(() -> new TimelineMath(Double.NaN), IllegalArgumentException.class, "NaN px/s rejected");
    }
}
