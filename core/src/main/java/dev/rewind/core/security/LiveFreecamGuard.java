package dev.rewind.core.security;

/**
 * Gatekeeper for every non-POV camera mode (INV-02, TC-F0-M3-01): requires a
 * valid offline token, rejects null/revoked tokens and any LIVE state. Also
 * blocks camera changes while the player is connected to a remote server.
 */
public final class LiveFreecamGuard {

    public enum CameraMode {
        POV,           // always allowed (it's just the normal view)
        FREE_CAM,
        FOLLOW,
        FORCE_FIRST_PERSON,
        FORCE_THIRD_PERSON,
        ORBIT
    }

    public enum ConnectionState {
        OFFLINE,
        SINGLEPLAYER,
        LIVE_MULTIPLAYER
    }

    private LiveFreecamGuard() {
    }

    /** Decision result. */
    public record Decision(boolean allowed, String reason) {
    }

    /**
     * Central check used by the playback UI and the render hook.
     */
    public static Decision check(CameraMode mode, PlaybackCapabilityToken token,
                                 ConnectionState connection) {
        if (mode == null) {
            return new Decision(false, "null camera mode");
        }
        if (mode == CameraMode.POV) {
            return new Decision(true, "POV is the normal client view");
        }
        if (token == null) {
            return new Decision(false, "missing playback capability token");
        }
        if (token.isRevoked()) {
            return new Decision(false, "playback capability token revoked");
        }
        if (token.kind() != PlaybackCapabilityToken.Kind.OFFLINE_PLAYBACK) {
            return new Decision(false, "wrong token kind");
        }
        if (connection == ConnectionState.LIVE_MULTIPLAYER) {
            return new Decision(false, "live multiplayer session: offline-only camera blocked");
        }
        return new Decision(true, "offline playback session");
    }

    /** Convenience for the FreecamController hotkey path. */
    public static boolean freecamAllowed(PlaybackCapabilityToken token, ConnectionState state) {
        return check(CameraMode.FREE_CAM, token, state).allowed();
    }
}
