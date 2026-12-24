package dev.rewind.core.ring;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F2-M1-02 (tracker) + TC-F2-M1-03 (storage estimator). */
public final class PinTrackerAndEstimatorTest implements Case {
    @Override
    public void run() {
        SegmentPinTracker tracker = new SegmentPinTracker();
        tracker.pin("seg_000001.mkv");
        tracker.pin("seg_000001.mkv");
        tracker.pin("seg_000001.mkv");
        Mini.eq(3, tracker.pinCount("seg_000001.mkv"), "3 pins on shared segment");
        tracker.unpin("seg_000001.mkv");
        Mini.eq(2, tracker.pinCount("seg_000001.mkv"), "unpin decrements");
        tracker.unpin("seg_000001.mkv");
        tracker.unpin("seg_000001.mkv");
        Mini.eq(0, tracker.pinCount("seg_000001.mkv"), "fully released");
        tracker.unpin("seg_000001.mkv"); // extra unpin harmless
        Mini.eq(0, tracker.pinCount("seg_000001.mkv"), "over-unpin safe");
        Mini.isTrue(tracker.canEvict("seg_000001.mkv"), "evictable when unpinned");
        tracker.pin("seg_000002.mkv");
        Mini.isTrue(!tracker.canEvict("seg_000002.mkv"), "not evictable while pinned");

        Mini.isTrue(tracker.lockForWrite("/out/clip.mp4"), "write lock acquired");
        Mini.isTrue(!tracker.lockForWrite("/out/clip.mp4"), "double lock refused");
        Mini.isTrue(!tracker.canEvict("/out/clip.mp4"), "locked path not evictable");
        tracker.unlockForWrite("/out/clip.mp4");
        Mini.isTrue(tracker.canEvict("/out/clip.mp4"), "unlocked again");

        // ---- StorageEstimator (plan §M2.1 numbers) ----
        // 1080p60 10 min, NVENC H264 (~8000 kbps baseline), game+mic FLAC
        double nvenc = StorageEstimator.estimateMb(600,
                StorageEstimator.baselineVideoBitrateKbps(1080, 60),
                StorageEstimator.VideoCodecClass.HW_H264, 900, 900);
        Mini.near(1.05 * 1024, nvenc, 150, "NVENC 1080p60 10min ~= 1.05 GB (plan example)");
        Mini.near(12_000.0d, StorageEstimator.baselineVideoBitrateKbps(1080, 60), 1.0d,
                "1080p60 baseline = 12 Mbps");
        double x264 = StorageEstimator.estimateMb(600,
                StorageEstimator.baselineVideoBitrateKbps(1080, 60),
                StorageEstimator.VideoCodecClass.X264_ULTRAFAST, 900, 900);
        Mini.near(1.9 * 1024, x264, 250, "x264 ultrafast ~= 1.9 GB (plan example)");
        Mini.gt(x264, nvenc, "x264 ultrafast costs more than NVENC");

        double av1 = StorageEstimator.estimateMb(600,
                StorageEstimator.baselineVideoBitrateKbps(1080, 60),
                StorageEstimator.VideoCodecClass.AV1, 900, 900);
        Mini.lt(av1, nvenc, "AV1 0.65 factor cheapest");
        double h265 = StorageEstimator.estimateMb(600,
                StorageEstimator.baselineVideoBitrateKbps(1080, 60),
                StorageEstimator.VideoCodecClass.H265, 900, 900);
        Mini.isTrue(h265 < nvenc && h265 > av1, "H.265 between AV1 and H264");

        // codec classification from config enums
        Mini.eq(StorageEstimator.VideoCodecClass.AV1, StorageEstimator.classify(
                dev.rewind.core.config.RwEnums.VideoCodec.AV1,
                dev.rewind.core.config.RwEnums.HwAccel.AUTO), "AV1 classification");
        Mini.eq(StorageEstimator.VideoCodecClass.X264_ULTRAFAST, StorageEstimator.classify(
                dev.rewind.core.config.RwEnums.VideoCodec.H264,
                dev.rewind.core.config.RwEnums.HwAccel.NONE), "CPU H264 -> ultrafast class");

        // 4K estimate is ~3x the 1080p one
        double nvenc4k = StorageEstimator.estimateMb(600,
                StorageEstimator.baselineVideoBitrateKbps(2160, 60),
                StorageEstimator.VideoCodecClass.HW_H264, 900, 900);
        Mini.near(8.83, nvenc4k / nvenc, 0.8, "4K ~= 8.8x 1080p storage (plan baselines)");

        // human strings
        Mini.contains(StorageEstimator.human(1075), "GB", "GB formatting");
        Mini.contains(StorageEstimator.human(500), "MB", "MB formatting");

        // zero duration
        Mini.eq(0.0d, StorageEstimator.estimateMb(0, 8000, StorageEstimator.VideoCodecClass.HW_H264, 900),
                "zero duration -> 0 MB");
    }
}
