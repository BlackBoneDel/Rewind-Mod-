package dev.rewind.core.security;

import dev.rewind.core.config.RwEnums;

/**
 * Competitive safety orchestration (INV-09, C39): SCREEN_PLUS_SCENE is off by
 * default, shows the deferred-X-Ray warning, and auto-degrades to SCREEN_ONLY
 * on excluded domains. The degradation decision is pure and testable.
 */
public final class CompetitiveSafetyPolicy {

    private final ServerExclusionPolicy exclusion;
    private final boolean showWarning;

    public CompetitiveSafetyPolicy(ServerExclusionPolicy exclusion, boolean showWarning) {
        this.exclusion = exclusion;
        this.showWarning = showWarning;
    }

    /** Final capture mode after policy evaluation. */
    public RwEnums.CaptureMode resolve(RwEnums.CaptureMode requested, String serverAddress,
                                       boolean safeModeActive) {
        if (safeModeActive) {
            return RwEnums.CaptureMode.SCREEN_ONLY;
        }
        if (requested != RwEnums.CaptureMode.SCREEN_PLUS_SCENE) {
            return requested;
        }
        if (!exclusion.sceneAllowed(serverAddress)) {
            return RwEnums.CaptureMode.SCREEN_ONLY;
        }
        return requested;
    }

    /** Warning text shown in settings and before enabling the scene layer. */
    public String warningText(String serverAddress) {
        if (!showWarning) {
            return "";
        }
        if (serverAddress != null && !exclusion.sceneAllowed(serverAddress)) {
            return "This server is in the exclusion list: scene capture is forced OFF.";
        }
        return "SCREEN_PLUS_SCENE stores local visual deltas that enable offline free camera. "
                + "In ranked/competitive play this behaves like deferred X-Ray: it is OFF by default "
                + "and you are responsible for respecting server rules.";
    }

    public ServerExclusionPolicy exclusion() {
        return exclusion;
    }
}
