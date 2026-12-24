package dev.rewind.core.capture;

import dev.rewind.core.memory.MemoryBudgets;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F2-M2-01: backpressure thresholds and drop accounting. */
public final class BackpressureTest implements Case {
    @Override
    public void run() {
        BackpressureController bp = new BackpressureController(12);
        Mini.eq(BackpressureController.State.NORMAL, bp.state(), "starts NORMAL");

        for (int i = 0; i < 7; i++) {
            Mini.isTrue(bp.offer(), "offer accepted at " + i);
        }
        Mini.eq(BackpressureController.State.NORMAL, bp.state(), "< 0.60 NORMAL");

        bp.offer();
        Mini.eq(BackpressureController.State.SOFT_THROTTLE, bp.state(), "0.60-0.85 SOFT_THROTTLE");

        for (int i = bp.size(); i < 11; i++) {
            bp.offer();
        }
        Mini.eq(BackpressureController.State.DROP_OLDEST_VIDEO, bp.state(), ">= 0.85 DROP_OLDEST");
        int sizeBefore = bp.size();
        Mini.isTrue(bp.offer(), "offer at full still accepts (oldest dropped)");
        Mini.eq(sizeBefore, bp.size(), "size stayed constant (oldest sacrificed)");
        Mini.eqLong(1, bp.droppedTotal(), "drop counted");
        Mini.eq(BackpressureController.State.DROP_OLDEST_VIDEO, bp.state(),
                "state stays DROP_OLDEST while saturated");

        bp.notifyDrop(33_333);
        Mini.eqLong(33_333, bp.droppedPtsGapUs(), "PTS gap recorded for CFR filler");
        Mini.eqLong(2, bp.droppedTotal(), "notifyDrop counts too");

        bp.poll();
        bp.poll();
        Mini.eq(BackpressureController.State.SOFT_THROTTLE, bp.state(), "draining returns to SOFT");
        for (int i = 0; i < 10; i++) {
            bp.poll();
        }
        Mini.eq(BackpressureController.State.NORMAL, bp.state(), "drained NORMAL");

        // LOW profile uses smaller queue
        BackpressureController low = BackpressureController.forProfile(MemoryBudgets.LOW);
        Mini.eq(8, low.capacity(), "LOW queue = 8");
        BackpressureController balanced = BackpressureController.forProfile(MemoryBudgets.BALANCED);
        Mini.eq(12, balanced.capacity(), "BALANCED queue = 12");

        // combined with CFR filler: 50-frame drop stays within 1 frame of true duration
        CfrFrameFiller filler = new CfrFrameFiller();
        long gapFrames = bp.droppedTotal();
        java.util.List<CfrFrameFiller.Slot> normalized =
                filler.normalize(java.util.List.of(
                                new CfrFrameFiller.Slot(0, 1, false),
                                new CfrFrameFiller.Slot(33_333 * (gapFrames + 1), 2, false)),
                        33_333, 2);
        Mini.eqLong(gapFrames + 2, normalized.size(), "CFR restores dropped frame slots");
    }
}
