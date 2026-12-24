package dev.rewind.core.security;

/**
 * The ONLY emitter of {@link PlaybackCapabilityToken} (INV-02). It refuses to
 * issue while a remote server connection is alive. Package-private constructor
 * use is impossible from other packages; PITest mutants that weaken the
 * connection check are killed by tests.
 */
public final class OfflinePlaybackSessionIssuer {

    private OfflinePlaybackSessionIssuer() {
    }

    /**
     * @param isConnectedToRemoteServer true while any multiplayer session is active
     * @throws SecurityException when a remote connection is alive
     */
    public static PlaybackCapabilityToken issue(long nowMs, String sessionId,
                                                boolean isConnectedToRemoteServer) {
        if (isConnectedToRemoteServer) {
            throw new SecurityException("offline-only capability: remote server connection active");
        }
        return new PlaybackCapabilityToken(nowMs, sessionId);
    }
}
