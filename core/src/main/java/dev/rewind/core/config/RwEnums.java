package dev.rewind.core.config;

/**
 * Every user-facing enum of RewindConfig v1 (plan V4.0 §M0.2, INV-07:
 * configurability total). One place so i18n keys can be generated from names.
 */
public final class RwEnums {

    private RwEnums() {
    }

    /** Priority #1 default mode; SCREEN_PLUS_SCENE requires the M3.3 PoC gate (INV-09). */
    public enum CaptureMode {
        SCREEN_ONLY,
        SCREEN_PLUS_SCENE
    }

    public enum LoadingScreenBehavior {
        RECORD_AS_IS,
        SKIP_UNTIL_WORLD_RENDER
    }

    public enum MemoryProfile {
        AUTO,
        LOW,
        BALANCED,
        CREATOR
    }

    public enum CaptureBackend {
        AUTO,
        OPENGL_PBO,
        VULKAN
    }

    /** GPU RGBA-&gt;NV12 shader usage; AUTO lets the platform adapter decide (GL 4.1 ceiling on macOS). */
    public enum GpuShaderMode {
        AUTO,
        ON,
        OFF
    }

    public enum ManualStartOverShadow {
        SNAP_PREVIOUS_KEYFRAME,
        WAIT_NEXT_KEYFRAME
    }

    public enum GameAudioBackend {
        AUTO,
        OPENAL_LOOPBACK_MASTER,
        OS_APP_LOOPBACK,
        DISABLED
    }

    public enum DiskAudioCodec {
        FLAC,
        OPUS,
        PCM
    }

    public enum HwAccel {
        AUTO,
        NVENC,
        AMF,
        QSV,
        VIDEOTOOLBOX,
        NONE
    }

    public enum QualityPreset {
        FAST,
        BALANCED,
        ULTRA,
        CUSTOM
    }

    public enum ColorStandard {
        BT709_TV,
        BT709_FULL
    }

    public enum Container {
        MP4,
        MKV,
        WEBM,
        MOV,
        GIF,
        PNG_SEQ
    }

    public enum VideoCodec {
        AUTO,
        H264,
        H265,
        AV1,
        PRORES
    }

    public enum HudStyle {
        DOT_TIMER,
        DOT_ONLY,
        FULL_STATS,
        HIDDEN
    }

    public enum HudPosition {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT,
        CUSTOM
    }

    public enum Theme {
        DARK_MODERN,
        HIGH_CONTRAST,
        MINECRAFT_NATIVE
    }

    public enum ColorblindPalette {
        NONE,
        DEUTERANOPIA,
        PROTANOPIA,
        TRITANOPIA
    }

    public enum LayoutMode {
        AUTO,
        COMPACT,
        DESKTOP,
        ULTRAWIDE
    }

    /** V4-04 / INV-05: LGPL channel is the recommended default; GPLv3 is an explicit user choice. */
    public enum FfmpegChannel {
        LGPL_RECOMMENDED,
        GPL_FULL
    }

    public enum ScrubAudio {
        MUTE
    }

    public enum SlowMoAudio {
        PRESERVE_PITCH,
        PITCH_SHIFT,
        MUTE
    }

    public enum ReverseAudio {
        MUTE,
        VHS_REVERSE
    }

    public enum FifoCleanupPolicy {
        OLDEST_UNPINNED
    }

    public enum AudioOutputMode {
        SINGLE_MIX,
        EMBEDDED_LABELED_TRACKS,
        SEPARATE_STEMS
    }
}
