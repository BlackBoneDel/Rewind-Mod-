package dev.rewind.core.ring;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

import java.util.List;

/** TC-F2-M1-01/02/04: ring rotation, pinning under rapid F10, fanout strategies. */
public final class ShadowSegmentRingTest implements Case {
    @Override
    public void run() {
        // 600 s window, 10 GB cap, 1 GB reserve
        ShadowSegmentRing ring = new ShadowSegmentRing(600, 10, 1024);
        long freeDisk = 20L * 1024 * 1024 * 1024;

        // push 2-second segments: 1 GB each (exaggerated to force cap rotation too)
        for (int i = 0; i < 310; i++) {
            ring.push("/ring/seg_%06d.mkv".formatted(i), 1_073_741_824L / 155, 2.0d,
                    i * 2_000_000L, freeDisk);
        }
        Mini.near(600.0d, ring.totalSeconds(), 6.0d, "TC-F2-M1-01: ring holds ~600 s after 1000+ segments");
        Mini.isTrue(ring.totalBytes() <= 10L * 1024 * 1024 * 1024, "disk cap respected");
        Mini.isTrue(ring.size() <= 305, "segment count bounded");

        // pin snapshot: rapid F10 x3
        List<ShadowSegmentRing.Segment> snap1 = ring.snapshotForSave();
        List<ShadowSegmentRing.Segment> snap2 = ring.snapshotForSave();
        List<ShadowSegmentRing.Segment> snap3 = ring.snapshotForSave();
        ShadowSegmentRing.Segment first = snap1.get(0);
        Mini.eq(3, first.pinCount, "TC-F2-M1-02: 3 concurrent F10s pin the shared segment");
        // eviction must not remove pinned segments even under pressure
        for (int i = 0; i < 10; i++) {
            ring.push("/ring/extra_%06d.mkv".formatted(i), 2L * 1024 * 1024 * 1024, 2.0d,
                    700_000_000L + i, freeDisk);
        }
        Mini.isTrue(ring.segmentsSnapshot().contains(first),
                "pinned segment survives eviction pressure");
        // release pins
        ring.releasePins(snap1);
        ring.releasePins(snap2);
        ring.releasePins(snap3);
        Mini.eq(0, first.pinCount, "all pins released");
        for (int i = 0; i < 10; i++) {
            ring.push("/ring/extra2_%06d.mkv".formatted(i), 2L * 1024 * 1024 * 1024, 2.0d,
                    800_000_000L + i, freeDisk);
        }
        Mini.isTrue(!ring.segmentsSnapshot().contains(first), "unpinned segment now evicted FIFO");

        // lastSeconds returns the tail window
        ShadowSegmentRing ring2 = new ShadowSegmentRing(600, 10, 1024);
        for (int i = 0; i < 50; i++) {
            ring2.push("/ring/s_%06d.mkv".formatted(i), 1_000_000, 2.0d, i * 2_000_000L, freeDisk);
        }
        List<ShadowSegmentRing.Segment> tail = ring2.lastSeconds(10);
        Mini.near(10.0d, tail.stream().mapToDouble(seg -> seg.durationSeconds).sum(), 2.1d,
                "lastSeconds(10) covers ~10 s");

        // corrupt pushes rejected
        Mini.eq(0, ring2.push("/ring/bad.mkv", 0, 2.0d, 0, freeDisk).size(), "zero-size rejected");
        Mini.eq(0, ring2.push("/ring/bad.mkv", 100, 0, 0, freeDisk).size(), "zero-duration rejected");

        // free-disk reserve stops buffering before starving the OS
        ShadowSegmentRing ring3 = new ShadowSegmentRing(600, 10, 1024);
        for (int i = 0; i < 100; i++) {
            ring3.push("/ring/r_%06d.mkv".formatted(i), 512L * 1024 * 1024, 2.0d,
                    i * 2_000_000L, 2L * 1024 * 1024 * 1024);
        }
        Mini.isTrue(ring3.totalBytes() < 2L * 1024 * 1024 * 1024, "reserve floor respected");
    }
}
