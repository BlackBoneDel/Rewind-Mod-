package dev.rewind.core.capture;

/**
 * loadingScreenBehavior state machine (Q27 / M1.2): RECORD_AS_IS records the
 * loading screen like any other frame; SKIP_UNTIL_WORLD_RENDER silently keeps
 * the recorder alive but emits no frames until the first world render.
 */
public final class LoadingSkipStateMachine {

    public enum Mode {
        RECORD_AS_IS,
        SKIP_UNTIL_WORLD_RENDER
    }

    public enum Phase {
        ANY,           // recording everything (menus, loading, world)
        WAITING_WORLD, // dropping frames until world render
        WORLD          // normal in-world capture
    }

    private final Mode mode;
    private Phase phase;

    public LoadingSkipStateMachine(Mode mode) {
        this.mode = mode == null ? Mode.RECORD_AS_IS : mode;
        this.phase = Phase.ANY;
    }

    public Phase phase() {
        return phase;
    }

    public Mode mode() {
        return mode;
    }

    /** The client entered a loading/connecting screen. */
    public void onLoadingScreenStarted() {
        if (mode == Mode.SKIP_UNTIL_WORLD_RENDER) {
            phase = Phase.WAITING_WORLD;
        }
    }

    /** The first real world frame was rendered. */
    public void onWorldRendered() {
        phase = Phase.WORLD;
    }

    /** The client returned to a menu (disconnected, quit). */
    public void onMenuOpened() {
        if (mode == Mode.SKIP_UNTIL_WORLD_RENDER) {
            phase = Phase.ANY;
        }
    }

    /** Should this frame be emitted to the encoder? */
    public boolean shouldCapture() {
        return mode == Mode.RECORD_AS_IS || phase != Phase.WAITING_WORLD;
    }
}
