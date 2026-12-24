package dev.rewind.core.ring;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks pin counts per segment path (TC-F2-M1-02): three concurrent F10
 * presses all pin the shared segments; a segment becomes deletable only when
 * its count reaches zero. FIFO eviction never throws FileNotFoundException
 * because eviction checks this tracker first.
 */
public final class SegmentPinTracker {

    private final Map<String, Integer> pins = new ConcurrentHashMap<>();
    private final Set<String> lockedForWrite = ConcurrentHashMap.newKeySet();

    public void pin(String path) {
        pins.merge(path, 1, Integer::sum);
    }

    public void unpin(String path) {
        Integer current = pins.get(path);
        if (current == null) {
            return;
        }
        if (current <= 1) {
            pins.remove(path);
        } else {
            pins.put(path, current - 1);
        }
    }

    public int pinCount(String path) {
        return pins.getOrDefault(path, 0);
    }

    /** Eviction is allowed only for unpinned, unlocked segments. */
    public boolean canEvict(String path) {
        return pinCount(path) == 0 && !lockedForWrite.contains(path);
    }

    /** Atomic write lock used while FFmpeg concatenates a snapshot. */
    public boolean lockForWrite(String destinationPath) {
        return lockedForWrite.add(destinationPath);
    }

    public void unlockForWrite(String destinationPath) {
        lockedForWrite.remove(destinationPath);
    }

    public Map<String, Integer> snapshot() {
        return new HashMap<>(pins);
    }

    public int pinnedSegmentCount() {
        return pins.size();
    }
}
