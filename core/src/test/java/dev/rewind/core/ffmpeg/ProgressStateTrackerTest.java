package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M1-02: out_time_us handling, N/A retention, misleading out_time_ms, audio-only renders. */
public final class ProgressStateTrackerTest implements Case {
    @Override
    public void run() {
        ProgressStateTracker t = new ProgressStateTracker(60_000_000L); // 60 s clip

        t.onProgressLine("frame=10");
        t.onProgressLine("fps=12.5");
        t.onProgressLine("out_time_us=1000000");
        Mini.near(1.67d, t.percent(), 0.01d, "1s of 60s = 1.67%");
        Mini.eqLong(10, t.framesSeen(), "frame parsed");
        Mini.near(12.5d, t.fpsSeen(), 0.001d, "fps parsed");

        // N/A must NOT reset the bar to 0
        t.onProgressLine("out_time_us=N/A");
        Mini.eqLong(1_000_000L, t.outTimeUs(), "N/A retains last valid");
        Mini.near(1.67d, t.percent(), 0.01d, "bar does not go backwards on N/A");

        // monotonic
        t.onProgressLine("out_time_us=500000");
        Mini.eqLong(1_000_000L, t.outTimeUs(), "backwards values ignored");

        // the out_time_ms trap: we only honor out_time_us (plan C12)
        t.onProgressLine("out_time_ms=59000000");
        Mini.eqLong(1_000_000L, t.outTimeUs(), "out_time_ms line ignored entirely");
        t.onProgressLine("out_time_us=59000000");
        Mini.near(98.33d, t.percent(), 0.01d, "98.33% before finish");
        Mini.lt(t.percent(), 99.95d, "capped below 100 until exit");

        // lookahead beyond total does not exceed 99.9
        t.onProgressLine("out_time_us=120000000");
        Mini.lt(t.percent(), 100.0d, "lookahead capped");

        // exit ok -> exactly 100
        t.onProgressLine("progress=end");
        t.markExitedOk();
        Mini.eq(100.0d, t.percent(), "exit 0 => 100%");

        // audio-only render (no frame/fps lines)
        ProgressStateTracker audio = new ProgressStateTracker(30_000_000L);
        audio.onProgressLine("out_time_us=15000000");
        audio.onProgressLine("frame=N/A");
        audio.onProgressLine("fps=N/A");
        Mini.near(50.0d, audio.percent(), 0.01d, "audio-only progress works");
        Mini.eqLong(-1, audio.framesSeen(), "frame stays -1 on N/A");
        Mini.eqLong(-1L, audio.etaSeconds(0), "no ETA without fps");

        // ETA with fps known
        ProgressStateTracker eta = new ProgressStateTracker(60_000_000L);
        eta.onProgressLine("frame=300");
        eta.onProgressLine("fps=60.0");
        Mini.eqLong(5L, eta.etaSeconds(600), "300/60 frames left = 5 s");

        // stderr is diagnostic only
        t.onStderrLine("[mpegts]NAL decoding failed 98%");
        Mini.eq("[mpegts]NAL decoding failed 98%", t.lastStderrLine(), "stderr retained");
        Mini.near(100.0d, t.percent(), 0.001d, "stderr % strings never parsed");

        // failure resets visible progress to 0
        ProgressStateTracker f = new ProgressStateTracker(60_000_000L);
        f.onProgressLine("out_time_us=1000000");
        f.markFailed();
        Mini.eq(0.0d, f.percent(), "failed render shows 0%");
        Mini.isTrue(f.isFailed(), "failed flag");
    }
}
