package dev.rewind.core.timeline;

import dev.rewind.core.memory.MemoryBudgets;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M5A-01: ring hits < 1 ms, budget-sized window, step math. */
public final class DecodedFrameRingTest implements Case {
    @Override
    public void run() {
        DecodedFrameRing ring = new DecodedFrameRing(MemoryBudgets.BALANCED, 30.0d);
        Mini.eq(120, ring.capacity(), "BALANCED ring = 120 proxy frames");

        // fill beyond capacity
        for (long i = 0; i < 200; i++) {
            ring.push(new DecodedFrameRing.Frame(i * 33_333L, ("f" + i).getBytes()));
        }
        Mini.eq(120, ring.size(), "ring bounded at capacity");
        Mini.isTrue(ring.hit(199 * 33_333L) != null, "newest frame hits");
        Mini.isTrue(ring.hit(150 * 33_333L) != null, "frame inside +/-60 window hits");
        Mini.isTrue(ring.hit(80 * 33_333L) == null, "frame beyond +/-60 window misses");
        Mini.isTrue(ring.hit(0) == null, "evicted frame misses");
        Mini.isTrue(ring.hit(-1_000_000L) == null, "outside window misses");

        // nearest landing
        DecodedFrameRing.Frame near = ring.nearest(199 * 33_333L + 1000);
        Mini.eqLong(199 * 33_333L, near.ptsUs(), "nearest lands on newest");

        // hit latency (should be far below 1 ms for 120 frames)
        long t0 = System.nanoTime();
        for (int i = 0; i < 10_000; i++) {
            ring.hit(199 * 33_333L);
        }
        long perHitNs = (System.nanoTime() - t0) / 10_000;
        Mini.lt(perHitNs / 1_000_000.0d, 1.0d, "TC-F1-M5A-01: hit < 1 ms (" + perHitNs + " ns)");

        // step math
        Mini.eqLong(33_333L, DecodedFrameRing.step(0, 30.0d, 1), "forward step");
        Mini.eqLong(-33_333L, DecodedFrameRing.step(0, 30.0d, -1), "backward step");
        Mini.eqLong(33_333L, DecodedFrameRing.step(33_333, 30.0d, 0),
                "direction 0 keeps position");

        ring.clear();
        Mini.eq(0, ring.size(), "clear empties");
        ring.push(null);
        Mini.eq(0, ring.size(), "null push ignored");

        // LOW profile ring smaller
        DecodedFrameRing low = new DecodedFrameRing(MemoryBudgets.LOW, 30.0d);
        Mini.eq(60, low.capacity(), "LOW ring = 60");
    }
}
