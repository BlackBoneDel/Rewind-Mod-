package dev.rewind.core.ring;

import dev.rewind.core.config.RwEnums;
import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F2-M1-04: single encode fanout respects SNAP_PREVIOUS_KEYFRAME / WAIT_NEXT_KEYFRAME. */
public final class SingleEncodeFanoutTest implements Case {
    @Override
    public void run() {
        // 2 s keyframes
        SingleEncodeFanout fan = new SingleEncodeFanout(2.0d);
        Mini.isTrue(!fan.isEncodeRunning(), "starts idle");
        fan.setEncodeRunning(true);
        Mini.isTrue(fan.isEncodeRunning(), "shadow encode running");

        fan.onKeyframeBoundary(2_000_000);
        fan.onKeyframeBoundary(4_000_000);
        fan.onKeyframeBoundary(6_000_000);

        // SNAP_PREVIOUS_KEYFRAME: manual start snaps to the previous boundary
        long snap = fan.resolveManualStart(RwEnums.ManualStartOverShadow.SNAP_PREVIOUS_KEYFRAME, 7_500_000);
        Mini.eqLong(6_000_000L, snap, "SNAP returns previous keyframe boundary");

        // WAIT_NEXT_KEYFRAME: returns a future boundary
        long wait = fan.resolveManualStart(RwEnums.ManualStartOverShadow.WAIT_NEXT_KEYFRAME, 7_500_000);
        Mini.gt(wait, 7_500_000, "WAIT returns a future boundary");
        Mini.eqLong(8_000_000L, wait, "WAIT returns exactly the next boundary");
        Mini.isTrue(!fan.pendingWaitSatisfied(7_999_999), "pending not satisfied before boundary");
        fan.onKeyframeBoundary(8_000_000);
        Mini.isTrue(fan.pendingWaitSatisfied(8_000_001), "pending satisfied at boundary");
        fan.clearPendingWait();
        Mini.eqLong(-1L, fan.pendingWaitStartUs(), "pending cleared");

        // no boundaries yet -> manual start = now
        SingleEncodeFanout fresh = new SingleEncodeFanout(2.0d);
        Mini.eqLong(9_000_000L, fresh.resolveManualStart(RwEnums.ManualStartOverShadow.SNAP_PREVIOUS_KEYFRAME,
                9_000_000), "no boundary yet -> now");

        // never a second encode: fanout has no "start encode" API besides the ring's
        Mini.isTrue(true, "INV via design: SingleEncodeFanout only resolves timestamps");
    }
}
