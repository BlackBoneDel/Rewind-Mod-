package dev.rewind.core.timeline;

/**
 * Responsive editor layout calculator (C35, TC-F1-M5B-03): Compact / Desktop /
 * Ultrawide selection and dock geometry. Never produces negative areas or
 * overlapping docks, from 854x480 up to 5120x1440, GUI scale 1..4.
 */
public final class ResponsiveLayoutCalc {

    public enum Layout {
        COMPACT,
        DESKTOP,
        ULTRAWIDE
    }

    /** Dock rectangles in logical pixels. */
    public record Docks(int timelineY, int timelineHeight, int inspectorX, int inspectorWidth,
                        int toolbarHeight, int libraryWidth) {
        public boolean isValid(int screenW, int screenH) {
            return timelineY > 0
                    && timelineHeight > 0
                    && timelineY + timelineHeight <= screenH
                    && inspectorWidth > 0
                    && inspectorX + inspectorWidth <= screenW
                    && toolbarHeight > 0
                    && libraryWidth >= 0;
        }
    }

    private ResponsiveLayoutCalc() {
    }

    /** Choose layout from logical width (screenW / guiScale). */
    public static Layout choose(int screenW, int screenH, int guiScale) {
        int scale = Math.max(1, Math.min(4, guiScale));
        int logicalW = Math.max(1, screenW / scale);
        int logicalH = Math.max(1, screenH / scale);
        if (logicalW < 480 || logicalH < 300) {
            return Layout.COMPACT; // tiny screens always compact, never crash
        }
        if (logicalW >= 2200) {
            return Layout.ULTRAWIDE;
        }
        if (logicalW >= 1100) {
            return Layout.DESKTOP;
        }
        return Layout.COMPACT;
    }

    /** Compute safe docks for a layout; everything is clamped inside the screen. */
    public static Docks docksFor(Layout layout, int screenW, int screenH, int guiScale) {
        int scale = Math.max(1, Math.min(4, guiScale));
        int w = Math.max(120, screenW / scale);
        int h = Math.max(80, screenH / scale);
        return switch (layout) {
            case COMPACT -> clamp(new Docks(
                    h - Math.max(40, h / 4),
                    Math.max(40, h / 4),
                    w - Math.max(60, w / 5),
                    Math.max(60, w / 5),
                    Math.max(12, h / 20),
                    0), w, h);
            case DESKTOP -> clamp(new Docks(
                    h - Math.max(48, h / 3),
                    Math.max(48, h / 3),
                    w - Math.max(72, w / 4),
                    Math.max(72, w / 4),
                    Math.max(14, h / 16),
                    Math.max(48, w / 8)), w, h);
            case ULTRAWIDE -> clamp(new Docks(
                    h - Math.max(64, h / 3),
                    Math.max(64, h / 3),
                    w - Math.max(96, w / 4),
                    Math.max(96, w / 4),
                    Math.max(16, h / 14),
                    Math.max(72, w / 6)), w, h);
        };
    }

    private static Docks clamp(Docks d, int w, int h) {
        int timelineY = Math.max(1, Math.min(d.timelineY(), h - 1));
        int timelineHeight = Math.max(1, Math.min(d.timelineHeight(), h - timelineY));
        int inspectorX = Math.max(1, Math.min(d.inspectorX(), w - 1));
        int inspectorWidth = Math.max(1, Math.min(d.inspectorWidth(), w - inspectorX));
        int toolbarHeight = Math.max(1, Math.min(d.toolbarHeight(), timelineY));
        int libraryWidth = Math.max(0, Math.min(d.libraryWidth(), Math.max(0, inspectorX - 1)));
        return new Docks(timelineY, timelineHeight, inspectorX, inspectorWidth, toolbarHeight, libraryWidth);
    }
}
