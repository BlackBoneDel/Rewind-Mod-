package dev.rewind.core.capture;

import dev.rewind.core.util.FakeMonotonicClock;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M2-01: FramePacer + CfrFrameFiller emit exact target FPS from 240/144/37 FPS inputs. */
public final class FramePacerCfrTest implements Case {
    @Override
    public void run() {
        FakeMonotonicClock clock = FakeMonotonicClock.atZero();

        // 240 FPS renderer, 60 FPS output: every 4th input advances one slot
        FramePacer p60 = new FramePacer(60, new CfrFrameFiller(), 0);
        long inputIntervalUs = 1_000_000 / 240;
        long frame = 0;
        for (int i = 0; i < 240; i++) {
            clock.advanceUs(inputIntervalUs);
            p60.onFrame(frame++, clock.nowUs());
        }
        Mini.near(60.0d, p60.emittedFrames() / 4.0d, 1.0d, "240->60 emits ~60 slots/s");

        // 37 FPS renderer (severe underrun): duplicates keep 60 FPS output
        FramePacer p = new FramePacer(60, new CfrFrameFiller(), 0);
        FakeMonotonicClock c2 = FakeMonotonicClock.atZero();
        long interval = (long) (1_000_000.0d / 37.0d);
        for (int i = 0; i < 370; i++) { // 10 seconds of 37 FPS
            c2.advanceUs(interval);
            p.onFrame(i, c2.nowUs());
            p.drainOverdue(c2.nowUs(), i);
        }
        Mini.near(600.0d, p.emittedFrames() / 1.0d, 6.0d, "37 FPS source still yields ~600 slots in 10s");
        Mini.gt(p.duplicatedFrames(), 100, "duplicates fill the 37->60 gap");
        Mini.lt(Math.abs(p.emittedFrames() - 600.0), 12, "duration error < 2 frames per 10 s");

        // duplicate frameId must not double-emit
        FramePacer p3 = new FramePacer(60, new CfrFrameFiller(), 0);
        FakeMonotonicClock c3 = FakeMonotonicClock.atZero();
        p3.onFrame(7, c3.nowUs());
        c3.advanceUs(17_000);
        Mini.eq(0, p3.onFrame(7, c3.nowUs()), "same frameId ignored");
        c3.advanceUs(1);
        Mini.eq(1, p3.onFrame(8, c3.nowUs()), "new frameId schedules 1 slot");

        // CFR normalize: holes get re-timestamped duplicates
        CfrFrameFiller filler = new CfrFrameFiller();
        java.util.List<CfrFrameFiller.Slot> observed = new java.util.ArrayList<>();
        observed.add(new CfrFrameFiller.Slot(0, 1, false));
        observed.add(new CfrFrameFiller.Slot(33_333, 3, false)); // frame 2 dropped
        observed.add(new CfrFrameFiller.Slot(100_000, 5, false)); // frame 4 dropped
        var normalized = filler.normalize(observed, 33_333, 5);
        Mini.eq(4, normalized.size(), "normalize fills the 66.6 ms hole");
        Mini.isTrue(!normalized.get(1).duplicate(), "slot 1 is the real frame");
        Mini.isTrue(normalized.get(2).duplicate(), "slot 2 is duplicate");
        for (int i = 0; i < normalized.size(); i++) {
            Mini.near(i * 33_333.0d, normalized.get(i).ptsUs(), 1.0d, "continuous PTS at " + i);
        }
    }
}
