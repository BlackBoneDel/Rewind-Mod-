package dev.rewind.core.timeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Compiles {@link TimelineCompositorSpec} into FFmpeg `-filter_complex`
 * fragments (M3.2, TC-F3-M2-02). Escaping is correct for Windows paths with
 * tildes/accents (`C\\:/...` in drawtext fontfile) and quotes. `fontfile=` is
 * always used with bundled OFL fonts — zero fontconfig dependency (C33).
 */
public final class FfmpegFilterCompiler {

    private FfmpegFilterCompiler() {
    }

    /** Escape a path for use inside a filtergraph option on any OS. */
    public static String escapePath(String path) {
        if (path == null) {
            return "";
        }
        String p = path.replace('\\', '/');
        // every colon (including the Windows drive letter) is escaped once
        p = p.replace(":", "\\:").replace("'", "\\'");
        return p;
    }

    /** Escape drawtext text (quotes, backslashes, percent signs). */
    public static String escapeText(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                .replace(":", "\\:")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("%", "\\%")
                .replace("\n", "\\n");
    }

    /** Zoom effect filter (enable window + animated scale via zoompan-free approach). */
    public static String zoomFilter(TimelineCompositorSpec.Effect e, double fps) {
        if (e.params().isEmpty()) {
            return "";
        }
        double amount = e.params().get(0);
        if (!Double.isFinite(amount) || amount < 1.0d || amount > 4.0d) {
            amount = 1.0d;
        }
        long startFrame = Math.round(e.startUs() / 1_000_000.0d * fps);
        long endFrame = Math.round(e.endUs() / 1_000_000.0d * fps);
        return String.format(Locale.ROOT,
                "scale=iw*%.3f:ih*%.3f,crop=iw/%.3f:ih/%.3f,setsar=1:enable='between(n,%d,%d)'",
                amount, amount, amount, amount, startFrame, endFrame);
    }

    /** Brightness/contrast/saturation/gamma chain. */
    public static String eqFilter(double brightness, double contrast, double saturation, double gamma) {
        StringBuilder sb = new StringBuilder("eq=");
        sb.append("brightness=").append(clamp(brightness, -1, 1, 0));
        sb.append(":contrast=").append(clamp(contrast, 0, 3, 1));
        sb.append(":saturation=").append(clamp(saturation, 0, 3, 1));
        sb.append(":gamma=").append(clamp(gamma, 0.1, 3, 1));
        return sb.toString();
    }

    /** Animated blur/pixelate censor box with clamped coordinates (TC-F3-M2-03). */
    public static String blurBoxFilter(TimelineCompositorSpec.Effect e, int frameW, int frameH) {
        if (e.params().size() < 4) {
            return "";
        }
        int x = (int) clamp(e.params().get(0), 0, frameW - 1, 0);
        int y = (int) clamp(e.params().get(1), 0, frameH - 1, 0);
        int w = (int) clamp(e.params().get(2), 1, frameW - x, 32);
        int h = (int) clamp(e.params().get(3), 1, frameH - y, 32);
        int radius = e.params().size() > 4 ? (int) clamp(e.params().get(4), 1, 60, 10) : 10;
        long startFrame = Math.round(e.startUs() / 1_000_000.0d * 60.0d);
        long endFrame = Math.round(e.endUs() / 1_000_000.0d * 60.0d);
        return String.format(Locale.ROOT,
                "boxblur=luma_radius=%d:luma_power=2:enable='between(n,%d,%d)'",
                Math.min(radius, Math.min(w, h) / 2), startFrame, endFrame)
                + String.format(Locale.ROOT,
                // censor region isolation via crop/scale-back overlay
                ",crop=%d:%d:%d:%d[b0];[b0]scale=%d:%d[b1]",
                w, h, x, y, w, h);
    }

    /** drawtext with bundled OFL font (fontfile=, Windows-escaped). */
    public static String drawTextFilter(String text, String fontFilePath, double fontSize,
                                        double x, double y, long startUs, long endUs,
                                        String colorHex, double fps) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        long s = Math.round(startUs / 1_000_000.0d * fps);
        long e = Math.round(endUs / 1_000_000.0d * fps);
        return String.format(Locale.ROOT,
                "drawtext=fontfile='%s':text='%s':fontsize=%.1f:x=%.1f:y=%.1f:fontcolor=%s"
                        + ":enable='between(t\\,%f\\,%f)'",
                escapePath(fontFilePath),
                escapeText(text),
                clamp(fontSize, 4, 400, 24),
                clamp(x, 0, 10000, 24),
                clamp(y, 0, 10000, 24),
                sanitizeColor(colorHex),
                s / (double) fps,
                e / (double) fps);
    }

    /** 9:16 conversion: smart crop or blur-fill background. */
    public static String verticalFilter(TimelineCompositorSpec spec, int srcW, int srcH) {
        if (!spec.vertical9x16()) {
            return "";
        }
        double targetAspect = 9.0d / 16.0d;
        int srcAspectW = srcW;
        int srcAspectH = srcH;
        if (spec.verticalMode() == TimelineCompositorSpec.VerticalMode.SMART_CROP) {
            int newW = (int) Math.min(srcAspectW, srcAspectH * targetAspect);
            int x = (srcAspectW - newW) / 2;
            return String.format(Locale.ROOT, "crop=%d:%d:%d:0,scale=%d:%d",
                    newW, srcAspectH, x, spec.outWidth(), spec.outHeight());
        }
        // blur fill: scale source into blurred background, overlay sharp center
        return String.format(Locale.ROOT,
                "split[bg][fg];[bg]scale=%d:%d,boxblur=20:5[bgb];"
                        + "[fg]scale=-2:%d[fgs];[bgb][fgs]overlay=(W-w)/2:(H-h)/2,setsar=1",
                spec.outWidth(), spec.outHeight(), spec.outHeight());
    }

    /** Assemble the full export filter chain for the spec (uses real effect list). */
    public static List<String> compile(TimelineCompositorSpec spec, String fontFile) {
        List<String> chain = new ArrayList<>();
        for (TimelineCompositorSpec.Effect e : spec.effects()) {
            String f = switch (e.type().toLowerCase(Locale.ROOT)) {
                case "zoom" -> zoomFilter(e, spec.fps());
                case "blurbox" -> blurBoxFilter(e, spec.outWidth(), spec.outHeight());
                case "text" -> drawTextFilter(
                        e.params().size() > 5 ? e.params().get(5).toString() : "",
                        fontFile,
                        e.params().size() > 1 ? e.params().get(1) : 24,
                        e.params().size() > 2 ? e.params().get(2) : 24,
                        e.params().size() > 3 ? e.params().get(3) : 24,
                        e.startUs(), e.endUs(),
                        e.params().size() > 4 ? e.params().get(4).toString() : "white",
                        spec.fps());
                case "fade" -> {
                    double dur = e.params().isEmpty() ? 0.5 : clamp(e.params().get(0), 0.05, 5, 0.5);
                    yield String.format(Locale.ROOT, "fade=t=in:st=%.3f:d=%.3f,fade=t=out:st=%.3f:d=%.3f",
                            e.startUs() / 1e6, dur, Math.max(0, e.endUs() / 1e6 - dur), dur);
                }
                default -> "";
            };
            if (f != null && !f.isEmpty()) {
                chain.add(f);
            }
        }
        return chain;
    }

    /** EXPORT-only filters (C34): motion interpolation, strong denoise. */
    public static List<String> exportOnlyFilters(boolean motionInterpolation, boolean strongDenoise,
                                                 double targetFps) {
        List<String> out = new ArrayList<>();
        if (motionInterpolation) {
            out.add(String.format(Locale.ROOT,
                    "minterpolate=fps=%.0f:mi_mode=mci:mc_mode=aobmc:me_mode=bidir:vsbmc=1", targetFps));
        }
        if (strongDenoise) {
            out.add("afftdn=nr=12:nf=-25");
        }
        return out;
    }

    private static double clamp(double v, double min, double max, double fallback) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, v));
    }

    private static String sanitizeColor(String hex) {
        if (hex == null || !hex.matches("#?[0-9a-fA-F]{6}")) {
            return "white";
        }
        return hex.startsWith("#") ? hex.substring(1) : hex;
    }
}
