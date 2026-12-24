package dev.rewind.fabric.audio;

import dev.rewind.core.config.RwEnums;

/**
 * Chooses the game-audio capture strategy at runtime (C16, M1.3): OPENAL
 * loopback master (preferred), OS app loopback (Windows WASAPI / PipeWire),
 or DISABLED. The OpenAL calls themselves live in the loom side; this planner
 * is pure and tested.
 */
public final class AudioBackendPlanner {

    public enum Availability {
        AVAILABLE,
        DEVICE_TAKEN_BY_OTHER_MOD,
        UNSUPPORTED_OS,
        HEADLESS
    }

    private AudioBackendPlanner() {
    }

    /** Resolve the effective backend from config + runtime availability. */
    public static RwEnums.GameAudioBackend resolve(RwEnums.GameAudioBackend configured,
                                                   boolean yieldDeviceToOtherMod,
                                                   Availability openalLoopback,
                                                   Availability osLoopback,
                                                   boolean safeModeActive) {
        if (safeModeActive || configured == RwEnums.GameAudioBackend.DISABLED) {
            return RwEnums.GameAudioBackend.DISABLED;
        }
        if (configured == RwEnums.GameAudioBackend.OPENAL_LOOPBACK_MASTER) {
            if (openalLoopback == Availability.AVAILABLE) {
                return configured;
            }
            if (openalLoopback == Availability.DEVICE_TAKEN_BY_OTHER_MOD && yieldDeviceToOtherMod) {
                return fallbackTo(osLoopback);
            }
            return RwEnums.GameAudioBackend.DISABLED;
        }
        if (configured == RwEnums.GameAudioBackend.OS_APP_LOOPBACK) {
            return osLoopback == Availability.AVAILABLE ? configured : RwEnums.GameAudioBackend.DISABLED;
        }
        // AUTO
        if (openalLoopback == Availability.AVAILABLE) {
            return RwEnums.GameAudioBackend.OPENAL_LOOPBACK_MASTER;
        }
        if (openalLoopback == Availability.DEVICE_TAKEN_BY_OTHER_MOD && yieldDeviceToOtherMod) {
            return fallbackTo(osLoopback);
        }
        return fallbackTo(osLoopback);
    }

    private static RwEnums.GameAudioBackend fallbackTo(Availability osLoopback) {
        return osLoopback == Availability.AVAILABLE
                ? RwEnums.GameAudioBackend.OS_APP_LOOPBACK
                : RwEnums.GameAudioBackend.DISABLED;
    }

    /** Re-engage after F3+T / USB headphone swap: atomic switch plan. */
    public static boolean shouldReengage(dev.rewind.core.config.RwEnums.GameAudioBackend current,
                                         Availability openalLoopback) {
        return current != RwEnums.GameAudioBackend.DISABLED
                && openalLoopback == Availability.AVAILABLE;
    }
}
