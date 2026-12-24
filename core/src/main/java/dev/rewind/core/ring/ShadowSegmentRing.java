package dev.rewind.core.ring;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Shadow Rewind circular buffer model (M2.1, INV-03): keeps the last
 * {@code maxDurationSeconds} of autonomous .mkv segments inside
 * {@code diskCapGb}, rotating FIFO (OLDEST_UNPINNED). Segments are never
 * deleted while pinned (F10 rapid-fire support, TC-F2-M1-01/02).
 *
 * The ring tracks segment *records* (paths, sizes, durations); FFmpeg writes
 * the actual files (C13: autonomous segments, no init.mp4).
 */
public final class ShadowSegmentRing {

    /** One segment record. */
    public static final class Segment {
        public final String path;
        public final long sizeBytes;
        public final double durationSeconds;
        public final Instant createdAt;
        public final long startUs;
        public int pinCount;

        Segment(String path, long sizeBytes, double durationSeconds, long startUs, Instant createdAt) {
            this.path = path;
            this.sizeBytes = sizeBytes;
            this.durationSeconds = durationSeconds;
            this.startUs = startUs;
            this.createdAt = createdAt;
            this.pinCount = 0;
        }

        public boolean isPinned() {
            return pinCount > 0;
        }
    }

    private final double maxDurationSeconds;
    private final long diskCapBytes;
    private final long minFreeDiskReserveBytes;
    private final ArrayDeque<Segment> segments = new ArrayDeque<>();
    private long totalBytes;
    private long totalSeconds;
    private long nextSegmentIndex;
    private long freeDiskBytesSupplier; // injected per-push

    public ShadowSegmentRing(double maxDurationSeconds, int diskCapGb, int minFreeDiskReserveMb) {
        this.maxDurationSeconds = maxDurationSeconds;
        this.diskCapBytes = diskCapGb * 1_073_741_824L;
        this.minFreeDiskReserveBytes = minFreeDiskReserveMb * 1_048_576L;
    }

    /** Push a completed segment; performs FIFO rotation honoring pins. Returns evicted segments. */
    public List<Segment> push(String path, long sizeBytes, double durationSeconds,
                              long startUs, long currentFreeDiskBytes) {
        List<Segment> evicted = new ArrayList<>();
        if (sizeBytes <= 0 || durationSeconds <= 0) {
            return evicted; // reject corrupt writes; FFmpeg will be diagnosed via stderr
        }
        this.freeDiskBytesSupplier = currentFreeDiskBytes;
        Segment s = new Segment(path, sizeBytes, durationSeconds, startUs, Instant.now());
        segments.addLast(s);
        totalBytes += sizeBytes;
        totalSeconds += durationSeconds;
        nextSegmentIndex++;
        return evict();
    }

    private List<Segment> evict() {
        List<Segment> evicted = new ArrayList<>();
        // duration ceiling
        while (totalSeconds > maxDurationSeconds + 1e-9 && segments.size() > 1) {
            Segment oldest = segments.peekFirst();
            if (oldest != null && oldest.isPinned()) {
                break; // never delete pinned segments (C13 robustness)
            }
            Segment removed = segments.pollFirst();
            if (removed != null) {
                totalBytes -= removed.sizeBytes;
                totalSeconds -= removed.durationSeconds;
                evicted.add(removed);
            }
        }
        // disk cap ceiling
        while (totalBytes > diskCapBytes && segments.size() > 1) {
            Segment oldest = segments.peekFirst();
            if (oldest != null && oldest.isPinned()) {
                break;
            }
            Segment removed = segments.pollFirst();
            if (removed != null) {
                totalBytes -= removed.sizeBytes;
                totalSeconds -= removed.durationSeconds;
                evicted.add(removed);
            }
        }
        // free-disk reserve: stop buffering before starving the OS
        while (freeDiskBytesSupplier - totalBytes < minFreeDiskReserveBytes && segments.size() > 1) {
            Segment oldest = segments.peekFirst();
            if (oldest != null && oldest.isPinned()) {
                break;
            }
            Segment removed = segments.pollFirst();
            if (removed != null) {
                totalBytes -= removed.sizeBytes;
                totalSeconds -= removed.durationSeconds;
                evicted.add(removed);
            }
        }
        return evicted;
    }

    /** Pin the current buffer contents for an F10 save; returns a snapshot path list. */
    public List<Segment> snapshotForSave() {
        List<Segment> snap = new ArrayList<>();
        for (Segment s : segments) {
            s.pinCount++;
            snap.add(s);
        }
        return snap;
    }

    /** Release pins of a completed save. */
    public void releasePins(List<Segment> snapshot) {
        if (snapshot == null) {
            return;
        }
        for (Segment s : snapshot) {
            if (s.pinCount > 0) {
                s.pinCount--;
            }
        }
    }

    /** Segments covering the last {@code seconds} (for SNAP_PREVIOUS_KEYFRAME saves). */
    public List<Segment> lastSeconds(double seconds) {
        List<Segment> out = new ArrayList<>();
        double acc = 0;
        var it = segments.descendingIterator();
        while (it.hasNext()) {
            Segment s = it.next();
            out.add(0, s);
            acc += s.durationSeconds;
            if (acc >= seconds) {
                break;
            }
        }
        return out;
    }

    public long totalBytes() {
        return totalBytes;
    }

    public double totalSeconds() {
        return totalSeconds;
    }

    public int size() {
        return segments.size();
    }

    public long nextSegmentIndex() {
        return nextSegmentIndex;
    }

    /** Expected path of the next segment (seg_%06d.mkv inside the ring dir). */
    public String nextSegmentPath(String ringDir) {
        return String.format("%s/seg_%06d.mkv", ringDir, nextSegmentIndex);
    }

    public List<Segment> segmentsSnapshot() {
        return new ArrayList<>(segments);
    }
}
