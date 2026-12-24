package dev.rewind.core.timeline;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M5B-03: no negative areas / overlaps from 854x480 to ultrawide, GUI scale 1..4. */
public final class ResponsiveLayoutTest implements Case {
    @Override
    public void run() {
        // layout choice
        Mini.eq(ResponsiveLayoutCalc.Layout.COMPACT,
                ResponsiveLayoutCalc.choose(854, 480, 4), "854x480 scale4 -> COMPACT");
        Mini.eq(ResponsiveLayoutCalc.Layout.DESKTOP,
                ResponsiveLayoutCalc.choose(1920, 1080, 1), "1920x1080 scale1 -> DESKTOP");
        Mini.eq(ResponsiveLayoutCalc.Layout.COMPACT,
                ResponsiveLayoutCalc.choose(1920, 1080, 4), "1920x1080 scale4 -> COMPACT");
        Mini.eq(ResponsiveLayoutCalc.Layout.ULTRAWIDE,
                ResponsiveLayoutCalc.choose(3440, 1440, 1), "3440x1440 -> ULTRAWIDE");
        Mini.eq(ResponsiveLayoutCalc.Layout.ULTRAWIDE,
                ResponsiveLayoutCalc.choose(5120, 1440, 1), "5120x1440 -> ULTRAWIDE");
        Mini.eq(ResponsiveLayoutCalc.Layout.ULTRAWIDE,
                ResponsiveLayoutCalc.choose(2200, 1080, 1), "2200 -> ULTRAWIDE boundary");
        Mini.eq(ResponsiveLayoutCalc.Layout.DESKTOP,
                ResponsiveLayoutCalc.choose(2199, 1080, 1), "2199 -> DESKTOP boundary");
        Mini.eq(ResponsiveLayoutCalc.Layout.COMPACT,
                ResponsiveLayoutCalc.choose(300, 200, 1), "tiny -> COMPACT never crashes");

        // full sweep: no negative areas, no overlaps, docks inside screen
        int[] widths = {854, 960, 1100, 1280, 1600, 1920, 2200, 2560, 3440, 5120};
        int[] heights = {480, 600, 720, 800, 900, 1080, 1200, 1440};
        for (int w : widths) {
            for (int h : heights) {
                for (int scale = 1; scale <= 4; scale++) {
                    ResponsiveLayoutCalc.Layout layout =
                            ResponsiveLayoutCalc.choose(w, h, scale);
                    ResponsiveLayoutCalc.Docks d =
                            ResponsiveLayoutCalc.docksFor(layout, w, h, scale);
                    Mini.isTrue(d.isValid(w / scale, h / scale),
                            "docks valid at " + w + "x" + h + " scale" + scale + " (" + layout + ")");
                    Mini.gt(d.timelineHeight(), 0, "timeline positive");
                    Mini.gt(d.inspectorWidth(), 0, "inspector positive");
                    Mini.isTrue(d.timelineY() >= d.toolbarHeight(),
                            "toolbar above timeline at " + w + "x" + h);
                }
            }
        }

        // specific: compact at 854x480 (GuiScale 2 => 427x240 logical)
        ResponsiveLayoutCalc.Docks compact =
                ResponsiveLayoutCalc.docksFor(ResponsiveLayoutCalc.Layout.COMPACT, 854, 480, 2);
        Mini.isTrue(compact.isValid(427, 240), "compact 427x240 valid");
        Mini.eq(0, compact.libraryWidth(), "compact hides library");
    }
}
