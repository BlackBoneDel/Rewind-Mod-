package dev.rewind.core.security;

/**
 * Capability token proving an OFFLINE playback session (INV-02, M0.3).
 *
 * The constructor is package-private and can only be invoked through
 * {@link OfflinePlaybackSessionIssuer}, which enforces
 * {@code isConnectedToRemoteServer == false}. FreeCamController refuses to run
 * without a valid, non-revoked token; unit tests and PITest verify every
 * rejection path.
 */
public final class PlaybackCapabilityToken {

    public enum Kind {
        OFFLINE_PLAYBACK
    }

    private final long issuedAtMs;
    private final String sessionId;
    private volatile boolean revoked;

    PlaybackCapabilityToken(long issuedAtMs, String sessionId) {
        this.issuedAtMs = issuedAtMs;
        this.sessionId = sessionId;
    }

    public long issuedAtMs() {
        return issuedAtMs;
    }

    public String sessionId() {
        return sessionId;
    }

    public Kind kind() {
        return Kind.OFFLINE_PLAYBACK;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public void revoke() {
        this.revoked = true;
    }
}
