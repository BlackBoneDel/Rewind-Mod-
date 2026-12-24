package dev.rewind.core.capture;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M4-01: every legal transition works, every illegal one is blocked. */
public final class RecordingStateMachineTest implements Case {
    @Override
    public void run() {
        RecordingStateMachine sm = new RecordingStateMachine();
        Mini.eq(RecordingStateMachine.State.IDLE, sm.state(), "starts IDLE");

        // full manual cycle
        sm.apply(RecordingStateMachine.Event.START, 0);
        Mini.eq(RecordingStateMachine.State.RECORDING, sm.state(), "START -> RECORDING");
        Mini.eqLong(10_000, sm.recordedDurationMs(10_000), "duration counts");
        sm.apply(RecordingStateMachine.Event.PAUSE, 5_000);
        Mini.eq(RecordingStateMachine.State.PAUSED, sm.state(), "PAUSE -> PAUSED");
        Mini.eqLong(5_000, sm.recordedDurationMs(9_000), "paused time excluded");
        sm.apply(RecordingStateMachine.Event.RESUME, 9_000);
        Mini.eq(RecordingStateMachine.State.RECORDING, sm.state(), "RESUME -> RECORDING");
        Mini.eqLong(6_000, sm.recordedDurationMs(10_000), "duration excludes paused 4s");
        sm.apply(RecordingStateMachine.Event.STOP, 10_000);
        Mini.eq(RecordingStateMachine.State.STOPPING, sm.state(), "STOP -> STOPPING");

        // double start blocked
        RecordingStateMachine fresh = new RecordingStateMachine();
        fresh.apply(RecordingStateMachine.Event.START, 0);
        Mini.eq(RecordingStateMachine.State.RECORDING, fresh.state(), "START from IDLE ok");
        RecordingStateMachine sm2 = new RecordingStateMachine();
        sm2.apply(RecordingStateMachine.Event.START, 0);
        Mini.throwsA(() -> sm2.apply(RecordingStateMachine.Event.START, 1),
                IllegalStateException.class, "double START blocked (no overwrite)");
        Mini.throwsA(() -> sm2.apply(RecordingStateMachine.Event.RESUME, 2),
                IllegalStateException.class, "RESUME without PAUSE blocked");
        Mini.throwsA(() -> sm2.apply(RecordingStateMachine.Event.RECOVERY_DONE, 3),
                IllegalStateException.class, "RECOVERY_DONE without RECOVERING blocked");

        // shadow save from IDLE (ring-only mode) and RECORDING
        Mini.isTrue(RecordingStateMachine.isLegal(RecordingStateMachine.State.IDLE,
                RecordingStateMachine.Event.SHADOW_SAVE), "F10 from IDLE legal");
        Mini.isTrue(RecordingStateMachine.isLegal(RecordingStateMachine.State.RECORDING,
                RecordingStateMachine.Event.SHADOW_SAVE), "F10 from RECORDING legal");

        // crash recovery path
        RecordingStateMachine sm3 = new RecordingStateMachine();
        sm3.apply(RecordingStateMachine.Event.START, 0);
        sm3.apply(RecordingStateMachine.Event.CRASH_ENTER_RECOVERY, 1);
        Mini.eq(RecordingStateMachine.State.RECOVERING, sm3.state(), "crash -> RECOVERING");
        sm3.apply(RecordingStateMachine.Event.START, 1);
        Mini.eq(RecordingStateMachine.State.RECORDING, sm3.state(), "START from RECOVERING legal");

        // full transition table consistency
        for (RecordingStateMachine.State from : RecordingStateMachine.State.values()) {
            for (RecordingStateMachine.Event e : RecordingStateMachine.Event.values()) {
                boolean legal = RecordingStateMachine.isLegal(from, e);
                Mini.eq(legal, canApply(from, e), "table matches runtime: " + from + " x " + e);
            }
        }
    }

    private static boolean canApply(RecordingStateMachine.State from, RecordingStateMachine.Event e) {
        RecordingStateMachine probe = new RecordingStateMachine();
        forceState(probe, from);
        try {
            probe.apply(e, 0);
            return true;
        } catch (IllegalStateException ex) {
            return false;
        }
    }

    private static void forceState(RecordingStateMachine sm, RecordingStateMachine.State target) {
        // drive the machine through legal events to reach each state
        switch (target) {
            case IDLE -> {
            }
            case RECORDING -> sm.apply(RecordingStateMachine.Event.START, 0);
            case PAUSED -> {
                sm.apply(RecordingStateMachine.Event.START, 0);
                sm.apply(RecordingStateMachine.Event.PAUSE, 1);
            }
            case STOPPING -> {
                sm.apply(RecordingStateMachine.Event.START, 0);
                sm.apply(RecordingStateMachine.Event.STOP, 1);
            }
            case RECOVERING -> sm.apply(RecordingStateMachine.Event.CRASH_ENTER_RECOVERY, 0);
        }
    }
}
