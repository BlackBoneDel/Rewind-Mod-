package dev.rewind.core.ffmpeg;

/**
 * Two-pass target-size bitrate math for Discord 10 MB / 25 MB presets
 * (TC-F4-M2-01):
 * <pre>
 *   B_video = max(200, (S_target_KB * 8 * 0.94) / T_dur_s - B_audio)
 * </pre>
 * The 0.94 factor is the container/mux overhead safety margin (6%).
 */
public final class TargetSizeBitrateCalc {

    private TargetSizeBitrateCalc() {
    }

    /**
     * @param targetSizeBytes total file size goal
     * @param durationSeconds clip duration (must be &gt; 0)
     * @param audioBitrateKbps audio track budget (sum of all audio tracks)
     * @return video bitrate in kbps (>= 200)
     */
    public static long videoBitrateKbps(long targetSizeBytes, double durationSeconds, long audioBitrateKbps) {
        if (durationSeconds <= 0) {
            throw new IllegalArgumentException("duration must be > 0");
        }
        if (targetSizeBytes <= 0) {
            throw new IllegalArgumentException("target size must be > 0");
        }
        double budgetBits = (targetSizeBytes / 1024.0d) * 8.0d * 0.94d;
        double videoKbps = budgetBits / durationSeconds - audioBitrateKbps;
        return Math.max(200L, (long) Math.floor(videoKbps));
    }

    /** Predicted final size in bytes for a computed bitrate (used for the margin test). */
    public static long predictedSizeBytes(long videoBitrateKbps, long audioBitrateKbps, double durationSeconds) {
        double bits = (videoBitrateKbps + audioBitrateKbps) * 1000.0d * durationSeconds;
        return (long) (bits / 8.0d * 1.06d); // 6% mux overhead assumption, inverse of 0.94
    }

    /** True when predicted size fits target with the plan's 6% margin. */
    public static boolean fitsWithinMargin(long targetSizeBytes, long predictedSizeBytes) {
        return predictedSizeBytes <= targetSizeBytes;
    }
}
