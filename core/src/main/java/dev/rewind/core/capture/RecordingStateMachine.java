package dev.rewind.core.capture;

/**
 * Master recording state machine (TC-F1-M4-01). Illegal transitions throw
 * IllegalStateException; a single atomic step per event keeps UI and capture
 * threads consistent. Shadow-save (F10) is allowed from RECORDING/PAUSED/IDLE.
 */
public final class RecordingStateMachine {

    public enum State {
        IDLE,
        RECORDING,
        PAUSED,
        STOPPING,
        RECOVERING
    }

    public enum Event {
        START,
        PAUSE,
        RESUME,
        STOP,
        SHADOW_SAVE,
        CRASH_ENTER_RECOVERY,
        RECOVERY_DONE
    }

    private State state = State.IDLE;
    private long startedAtMs;
    private long pausedAccumulatedMs;
    private long pauseStartedMs;

    public State state() {
        return state;
    }

    public long startedAtMs() {
        return startedAtMs;
    }

    /** Effective recorded duration (excludes paused time). */
    public long recordedDurationMs(long nowMs) {
        if (state == State.PAUSED) {
            return Math.max(0, pauseStartedMs - startedAtMs - pausedAccumulatedMs);
        }
        return Math.max(0, nowMs - startedAtMs - pausedAccumulatedMs);
    }

    public synchronized State apply(Event event, long nowMs) {
        switch (event) {
            case START -> {
                if (state != State.IDLE && state != State.RECOVERING) {
                    throw new IllegalStateException("START requires IDLE, got " + state);
                }
                state = State.RECORDING;
                startedAtMs = nowMs;
                pausedAccumulatedMs = 0;
            }
            case PAUSE -> {
                if (state != State.RECORDING) {
                    throw new IllegalStateException("PAUSE requires RECORDING, got " + state);
                }
                state = State.PAUSED;
                pauseStartedMs = nowMs;
            }
            case RESUME -> {
                if (state != State.PAUSED) {
                    throw new IllegalStateException("RESUME requires PAUSED, got " + state);
                }
                pausedAccumulatedMs += Math.max(0, nowMs - pauseStartedMs);
                state = State.RECORDING;
            }
            case STOP -> {
                if (state != State.RECORDING && state != State.PAUSED) {
                    throw new IllegalStateException("STOP requires RECORDING or PAUSED, got " + state);
                }
                state = State.STOPPING;
            }
            case SHADOW_SAVE -> {
                if (state != State.RECORDING && state != State.PAUSED && state != State.IDLE) {
                    throw new IllegalStateException("SHADOW_SAVE requires RECORDING/PAUSED/IDLE, got " + state);
                }
                // ring saves segments; state unchanged (IDLE keeps ring-only mode working)
            }
            case CRASH_ENTER_RECOVERY -> {
                if (state == State.RECOVERING) {
                    throw new IllegalStateException("already RECOVERING");
                }
                state = State.RECOVERING;
            }
            case RECOVERY_DONE -> {
                if (state != State.RECOVERING) {
                    throw new IllegalStateException("RECOVERY_DONE requires RECOVERING, got " + state);
                }
                state = State.IDLE;
            }
        }
        return state;
    }

    /** Transition table used by tests and diagnostics to print legality. */
    public static boolean isLegal(State from, Event e) {
        return switch (e) {
            case START -> from == State.IDLE || from == State.RECOVERING;
            case PAUSE -> from == State.RECORDING;
            case RESUME -> from == State.PAUSED;
            case STOP -> from == State.RECORDING || from == State.PAUSED;
            case SHADOW_SAVE -> from == State.RECORDING || from == State.PAUSED || from == State.IDLE;
            case CRASH_ENTER_RECOVERY -> from != State.RECOVERING;
            case RECOVERY_DONE -> from == State.RECOVERING;
        };
    }
}
