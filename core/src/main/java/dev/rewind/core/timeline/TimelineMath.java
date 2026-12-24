package dev.rewind.core.timeline;

/**
 * Bidirectional exact conversions between timeline pixels, timestamps and
 * frame indices (TC-F1-M5B-01). All math is double-safe: no NaN, no drift
 * when dragging back and forth.
 */
public final class TimelineMath {

    private final double pixelsPerSecond;

    public TimelineMath(double pixelsPerSecond) {
        if (pixelsPerSecond <= 0 || !Double.isFinite(pixelsPerSecond)) {
            throw new IllegalArgumentException("pixelsPerSecond must be finite and > 0");
        }
        this.pixelsPerSecond = pixelsPerSecond;
    }

    public double pixelsPerSecond() {
        return pixelsPerSecond;
    }

    /** timestamp (ms) -> pixel X. */
    public double msToPixel(double ms) {
        if (!Double.isFinite(ms)) {
            return 0;
        }
        return Math.max(0, ms / 1000.0d * pixelsPerSecond);
    }

    /** pixel X -> timestamp (ms). */
    public double pixelToMs(double x) {
        if (!Double.isFinite(x)) {
            return 0;
        }
        return Math.max(0, x / pixelsPerSecond * 1000.0d);
    }

    /** timestamp (ms) -> frame index at the given fps. */
    public static long msToFrame(double ms, double fps) {
        if (fps <= 0 || !Double.isFinite(ms)) {
            return 0;
        }
        return Math.round(ms / 1000.0d * fps);
    }

    /** frame index -> timestamp (ms) at the given fps. */
    public static double frameToMs(long frame, double fps) {
        if (fps <= 0) {
            return 0;
        }
        return frame / fps * 1000.0d;
    }

    /** Snap a timestamp (ms) to the nearest frame boundary. */
    public static double snapToFrame(double ms, double fps) {
        return frameToMs(msToFrame(ms, fps), fps);
    }

    /** Clamp a timestamp into [0, duration]. */
    public static double clamp(double ms, double durationMs) {
        return Math.max(0, Math.min(durationMs, ms));
    }

    /** Snap to grid when timelineSnap is enabled (ms granularity). */
    public static double snap(double ms, double gridMs, boolean enabled) {
        if (!enabled || gridMs <= 0) {
            return Math.max(0, ms);
        }
        return Math.max(0, Math.round(ms / gridMs) * gridMs);
    }
}
