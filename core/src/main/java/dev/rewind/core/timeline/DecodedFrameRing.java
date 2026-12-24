package dev.rewind.core.timeline;

import dev.rewind.core.memory.MemoryBudgets;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Bounded ring of decoded preview frames for scrubbing/stepping (M1.5A,
 * TC-F1-M5A-01): hits return in &lt; 1 ms without external seeks; the window
 * is +/-60 proxy frames sized by the memory budget.
 */
public final class DecodedFrameRing {

    /** One preview frame slot. */
    public record Frame(long ptsUs, byte[] compressedProxy) {
    }

    private final Deque<Frame> ring = new ArrayDeque<>();
    private final int maxFrames;
    private final long windowUs;
    private long centerPtsUs = -1;

    public DecodedFrameRing(MemoryBudgets budget, double proxyFps) {
        int frames = switch (budget) {
            case LOW -> 60;
            case BALANCED -> 120;
            case CREATOR -> 240;
        };
        this.maxFrames = Math.max(30, frames);
        this.windowUs = (long) (60.0d / Math.max(1, proxyFps) * 1_000_000.0d);
    }

    /** Push a decoded frame (caller releases older ones via the budget). */
    public void push(Frame f) {
        if (f == null) {
            return;
        }
        ring.addLast(f);
        centerPtsUs = f.ptsUs();
        while (ring.size() > maxFrames) {
            ring.removeFirst();
        }
    }

    /** Exact hit inside the window (&lt; 1 ms, no seek). */
    public Frame hit(long ptsUs) {
        if (Math.abs(ptsUs - centerPtsUs) > windowUs) {
            return null; // outside ring window: caller must issue a real seek
        }
        for (Frame f : ring) {
            if (f.ptsUs() == ptsUs) {
                return f;
            }
        }
        return null;
    }

    /** Nearest frame in the ring (for scrub landings). */
    public Frame nearest(long ptsUs) {
        Frame best = null;
        long bestDist = Long.MAX_VALUE;
        for (Frame f : ring) {
            long d = Math.abs(f.ptsUs() - ptsUs);
            if (d < bestDist) {
                bestDist = d;
                best = f;
            }
        }
        return best;
    }

    public int size() {
        return ring.size();
    }

    public int capacity() {
        return maxFrames;
    }

    public void clear() {
        ring.clear();
        centerPtsUs = -1;
    }

    /** Frame stepping: pts of the next frame at proxyFps. */
    public static long step(long ptsUs, double proxyFps, int direction) {
        long step = (long) (1_000_000.0d / Math.max(1.0d, proxyFps));
        long dir = direction == 0 ? 0L : (direction < 0 ? -1L : 1L);
        return ptsUs + step * dir;
    }
}
