package dev.rewind.core.timeline;

import dev.rewind.core.config.RwEnums;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified compositor spec (C32, M3.2): ONE description of the timeline that
 * compiles both to (a) preview parameters over the proxy and (b) FFmpeg
 * `-filter_complex` for export — preview and export can never diverge.
 */
public record TimelineCompositorSpec(
        Range range,
        int outWidth,
        int outHeight,
        double fps,
        RwEnums.Container container,
        boolean vertical9x16,
        VerticalMode verticalMode,
        List<Effect> effects,
        boolean mixGameAudio,
        boolean mixMicAudio,
        double gameVolume,
        double micVolume,
        RwEnums.ColorStandard colorStandard) {

    /** One effect layer. */
    public record Effect(String type, long startUs, long endUs, List<Double> params,
                         InterpolationMath.Curve curve) {
    }

    public record Range(long startUs, long endUs) {
        public long durationUs() {
            return Math.max(0, endUs - startUs);
        }
    }

    public enum VerticalMode {
        SMART_CROP,
        BLUR_FILL
    }

    public TimelineCompositorSpec {
        if (range == null || range.endUs() <= range.startUs()) {
            throw new IllegalArgumentException("invalid range");
        }
        if (outWidth <= 0 || outHeight <= 0 || fps <= 0) {
            throw new IllegalArgumentException("invalid output geometry");
        }
        effects = effects == null ? List.of() : List.copyOf(effects);
        verticalMode = verticalMode == null ? VerticalMode.BLUR_FILL : verticalMode;
        gameVolume = Double.isNaN(gameVolume) ? 1.0 : Math.max(0, Math.min(2.0, gameVolume));
        micVolume = Double.isNaN(micVolume) ? 1.0 : Math.max(0, Math.min(2.0, micVolume));
        colorStandard = colorStandard == null ? RwEnums.ColorStandard.BT709_TV : colorStandard;
    }

    /** Preset geometries (Q63): 720p / 1080p / 1440p / 4K / 9:16. */
    public static int[] presetGeometry(String preset) {
        return switch (preset.toLowerCase(java.util.Locale.ROOT)) {
            case "720p" -> new int[]{1280, 720};
            case "1080p" -> new int[]{1920, 1080};
            case "1440p" -> new int[]{2560, 1440};
            case "4k" -> new int[]{3840, 2160};
            case "9:16" -> new int[]{1080, 1920};
            default -> new int[]{1920, 1080};
        };
    }
}
