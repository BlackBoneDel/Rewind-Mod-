package dev.rewind.fabric.scene;

import dev.rewind.core.config.RwEnums;
import dev.rewind.core.security.CompetitiveSafetyPolicy;

/**
 * Runtime gate for SCREEN_PLUS_SCENE (M3.3A/B, INV-09): combines config,
 * safe mode, competitive policy and the M3.3-PoC verdict. The scene layer can
 * never activate while any of these says no.
 */
public final class SceneCaptureGate {

    public enum PoCVerdict {
        GO,
        NO_GO,
        PENDING
    }

    private final CompetitiveSafetyPolicy policy;
    private final PoCVerdict verdict;

    public SceneCaptureGate(CompetitiveSafetyPolicy policy, PoCVerdict verdict) {
        this.policy = policy;
        this.verdict = verdict == null ? PoCVerdict.PENDING : verdict;
    }

    /** Final decision for a session. */
    public RwEnums.CaptureMode effectiveMode(RwEnums.CaptureMode requested, String serverAddress,
                                             boolean safeModeActive) {
        if (verdict != PoCVerdict.GO) {
            return RwEnums.CaptureMode.SCREEN_ONLY;
        }
        return policy.resolve(requested, serverAddress, safeModeActive);
    }

    /** Budget tops for scene snapshots (C38): 512 entities / 2000 particles. */
    public static int maxEntities() {
        return 512;
    }

    public static int maxParticles() {
        return 2000;
    }

    public static double maxEntityDistance() {
        return 64.0d;
    }
}
