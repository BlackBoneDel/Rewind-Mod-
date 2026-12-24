package dev.rewind.core.ring;

import dev.rewind.core.config.RwEnums;

/**
 * Realistic storage estimator shown in Settings BEFORE Shadow Rewind is
 * enabled (C26, TC-F2-M1-03):
 * <pre>
 *   S_est_MB = (T_seg * (B_video * f_enc + sum(B_audio)) ) / (8 * 1024) * 1.08
 * </pre>
 * with encoder factors: AV1 0.65, H.265 0.75, HW H.264 1.0, libx264 ultrafast 1.85.
 */
public final class StorageEstimator {

    public enum VideoCodecClass {
        AV1(0.65d),
        H265(0.75d),
        HW_H264(1.0d),
        X264_ULTRAFAST(1.85d);

        public final double factor;

        VideoCodecClass(double factor) {
            this.factor = factor;
        }
    }

    private StorageEstimator() {
    }

    public static VideoCodecClass classify(dev.rewind.core.config.RwEnums.VideoCodec codec,
                                           dev.rewind.core.config.RwEnums.HwAccel hwAccel) {
        if (codec == RwEnums.VideoCodec.AV1) {
            return VideoCodecClass.AV1;
        }
        if (codec == RwEnums.VideoCodec.H265) {
            return VideoCodecClass.H265;
        }
        if (hwAccel == RwEnums.HwAccel.NONE) {
            return VideoCodecClass.X264_ULTRAFAST;
        }
        return VideoCodecClass.HW_H264;
    }

    /**
     * Estimated storage in MB for a Shadow Rewind window.
     *
     * @param durationSeconds  buffer window (e.g. 600)
     * @param videoBitrateKbps nominal video bitrate at the target resolution/fps
     * @param codecClass       encoder efficiency class
     * @param audioBitratesKbps sum of every enabled audio track bitrate
     */
    public static double estimateMb(double durationSeconds, long videoBitrateKbps,
                                    VideoCodecClass codecClass, long... audioBitratesKbps) {
        if (durationSeconds <= 0) {
            return 0;
        }
        long audioSum = 0;
        for (long b : audioBitratesKbps) {
            audioSum += Math.max(0, b);
        }
        double totalKbps = videoBitrateKbps * codecClass.factor + audioSum;
        return (durationSeconds * totalKbps) / (8.0d * 1024.0d) * 1.08d;
    }

    /** Nominal video bitrate (kbps) for a resolution/fps pair (H.264-class baseline). */
    public static long baselineVideoBitrateKbps(int height, double fps) {
        double f = Math.max(24, Math.min(240, fps));
        return switch (height) {
            case 720 -> Math.round(5000 * f / 30.0d);
            case 1080 -> Math.round(6000 * f / 30.0d);
            case 1440 -> Math.round(21000 * f / 30.0d);
            case 2160 -> Math.round(60000 * f / 30.0d);
            default -> Math.round(4000 * f / 30.0d);
        };
    }

    /** Human string for the Settings UI ("~1.05 GB", "~1.9 GB"). */
    public static String human(double mb) {
        if (mb >= 1024) {
            return String.format("~%.2f GB", mb / 1024.0d);
        }
        return String.format("~%.0f MB", mb);
    }
}
