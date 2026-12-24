package dev.rewind.core.security;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F0-M3-01 + TC-F3-M3B-02: token checks block every live-freecam path. */
public final class LiveFreecamGuardTest implements Case {
    @Override
    public void run() {
        // issuance requires offline
        PlaybackCapabilityToken token =
                OfflinePlaybackSessionIssuer.issue(1000, "sess-1", false);
        Mini.eq(PlaybackCapabilityToken.Kind.OFFLINE_PLAYBACK, token.kind(), "offline kind");
        Mini.eq("sess-1", token.sessionId(), "session id");
        Mini.eqLong(1000L, token.issuedAtMs(), "issued at");
        Mini.isTrue(!token.isRevoked(), "not revoked");

        Mini.throwsA(() -> OfflinePlaybackSessionIssuer.issue(1, "x", true),
                SecurityException.class, "TC-F0-M3-01: live MP blocks issuance");

        // freecam with valid offline token in OFFLINE state
        Mini.isTrue(LiveFreecamGuard.freecamAllowed(token, LiveFreecamGuard.ConnectionState.OFFLINE),
                "freecam OK offline");
        Mini.isTrue(LiveFreecamGuard.freecamAllowed(token, LiveFreecamGuard.ConnectionState.SINGLEPLAYER),
                "freecam OK singleplayer");
        Mini.isTrue(!LiveFreecamGuard.freecamAllowed(token, LiveFreecamGuard.ConnectionState.LIVE_MULTIPLAYER),
                "TC-F3-M3B-02: freecam blocked in live MP");

        // null token
        Mini.isTrue(!LiveFreecamGuard.freecamAllowed(null, LiveFreecamGuard.ConnectionState.OFFLINE),
                "null token blocked");

        // revoked token
        token.revoke();
        Mini.isTrue(token.isRevoked(), "revoked flag");
        Mini.isTrue(!LiveFreecamGuard.freecamAllowed(token, LiveFreecamGuard.ConnectionState.OFFLINE),
                "revoked token blocked");

        // all non-POV modes require the token
        for (LiveFreecamGuard.CameraMode mode : LiveFreecamGuard.CameraMode.values()) {
            if (mode == LiveFreecamGuard.CameraMode.POV) {
                continue;
            }
            var decision = LiveFreecamGuard.check(mode, null, LiveFreecamGuard.ConnectionState.OFFLINE);
            Mini.isTrue(!decision.allowed(), mode + " requires token");
        }
        // POV always allowed
        Mini.isTrue(LiveFreecamGuard.check(LiveFreecamGuard.CameraMode.POV, null,
                LiveFreecamGuard.ConnectionState.LIVE_MULTIPLAYER).allowed(), "POV allowed in MP");
        PlaybackCapabilityToken fresh =
                OfflinePlaybackSessionIssuer.issue(2000, "sess-2", false);
        Mini.isTrue(LiveFreecamGuard.check(LiveFreecamGuard.CameraMode.FREE_CAM, fresh,
                LiveFreecamGuard.ConnectionState.OFFLINE).allowed(), "FREE_CAM with token");
        Mini.isTrue(LiveFreecamGuard.check(LiveFreecamGuard.CameraMode.ORBIT, fresh,
                LiveFreecamGuard.ConnectionState.SINGLEPLAYER).allowed(), "ORBIT offline");
        Mini.isTrue(LiveFreecamGuard.check(LiveFreecamGuard.CameraMode.FOLLOW, token,
                LiveFreecamGuard.ConnectionState.LIVE_MULTIPLAYER).allowed() == false,
                "FOLLOW blocked in MP even with token");
        Mini.isTrue(LiveFreecamGuard.check(null, token, LiveFreecamGuard.ConnectionState.OFFLINE)
                .allowed() == false, "null mode blocked");
    }
}
