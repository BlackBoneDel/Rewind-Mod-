package dev.rewind.core.ffmpeg;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F4-M2-01: Discord 10/25 MB target-size math with the 6% margin. */
public final class TargetSizeBitrateTest implements Case {
    @Override
    public void run() {
        long MB = 1024L * 1024;
        // 10 MB, 60 s clip, 128 kbps audio
        long b10 = TargetSizeBitrateCalc.videoBitrateKbps(10 * MB, 60.0d, 128);
        long predicted10 = TargetSizeBitrateCalc.predictedSizeBytes(b10, 128, 60.0d);
        Mini.isTrue(TargetSizeBitrateCalc.fitsWithinMargin(10 * MB, predicted10),
                "10 MB target fits with margin (" + predicted10 / MB + " MB)");
        Mini.gt(b10, 200, "not clamped to floor");

        // 25 MB
        long b25 = TargetSizeBitrateCalc.videoBitrateKbps(25 * MB, 60.0d, 128);
        Mini.gt(b25, b10, "25 MB gives higher bitrate than 10 MB");

        // short clip clamps to the 200 kbps floor
        long tiny = TargetSizeBitrateCalc.videoBitrateKbps(2 * MB, 3600.0d, 128);
        Mini.eqLong(200L, tiny, "floor 200 kbps enforced");

        // 2 MB, 10 s
        long b2 = TargetSizeBitrateCalc.videoBitrateKbps(2 * MB, 10.0d, 96);
        Mini.isTrue(TargetSizeBitrateCalc.fitsWithinMargin(2 * MB,
                        TargetSizeBitrateCalc.predictedSizeBytes(b2, 96, 10.0d)),
                "2 MB target fits");

        // 50 MB long clip
        long b50 = TargetSizeBitrateCalc.videoBitrateKbps(50 * MB, 300.0d, 160);
        Mini.isTrue(TargetSizeBitrateCalc.fitsWithinMargin(50 * MB,
                        TargetSizeBitrateCalc.predictedSizeBytes(b50, 160, 300.0d)),
                "50 MB target fits");

        // audio bitrate eats the video budget
        long bHeavyAudio = TargetSizeBitrateCalc.videoBitrateKbps(10 * MB, 60.0d, 510);
        Mini.lt(bHeavyAudio, b10, "heavier audio leaves less for video");

        // invalid args
        Mini.throwsA(() -> TargetSizeBitrateCalc.videoBitrateKbps(10 * MB, 0, 128),
                IllegalArgumentException.class, "zero duration rejected");
        Mini.throwsA(() -> TargetSizeBitrateCalc.videoBitrateKbps(-1, 60, 128),
                IllegalArgumentException.class, "negative size rejected");
    }
}
