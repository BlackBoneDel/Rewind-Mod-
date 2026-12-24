package dev.rewind.core.capture;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F1-M2-02: even dimensions, letterbox correctness, 0x0 and HiDPI 2x. */
public final class ResolutionAdapterTest implements Case {
    @Override
    public void run() {
        // even clamp
        Mini.eq(1280, ResolutionAdapter.even(1281), "even(1281)");
        Mini.eq(1280, ResolutionAdapter.even(1280), "even(1280)");
        Mini.eq(2, ResolutionAdapter.even(3), "even(3) -> 2");

        // sessionSize preserves aspect & stays even
        int[] s = ResolutionAdapter.sessionSize(1920, 1080, 540);
        Mini.eq(960, s[0], "1080p -> 540p width");
        Mini.eq(540, s[1], "1080p -> 540p height");
        int[] odd = ResolutionAdapter.sessionSize(1919, 1079, 539);
        Mini.eq(0, odd[0] % 2, "odd width forced even");
        Mini.eq(0, odd[1] % 2, "odd height forced even");

        // exact-fit geometry (16:9 -> 16:9)
        var g = ResolutionAdapter.plan(1920, 1080, 960, 540);
        Mini.isTrue(g.isValid(), "16:9 geometry valid");
        Mini.isTrue(!g.letterbox(), "no letterbox for same aspect");

        // ultrawide source into 16:9: letterbox (full width, bars top/bottom)
        var g2 = ResolutionAdapter.plan(2560, 1080, 960, 540);
        Mini.isTrue(g2.letterbox(), "ultrawide letterboxed");
        Mini.eq(960, g2.dstX1() - g2.dstX0(), "letterbox width full");
        Mini.lt(g2.dstY1() - g2.dstY0(), 540, "letterbox height reduced");
        Mini.gt(g2.dstY0(), 0, "top bar exists");
        Mini.near(405.0d, g2.dstY1() - g2.dstY0(), 4.0d, "aspect-fit height ~405");

        // 4:3 source into 16:9: pillarbox (full height, bars left/right)
        var g3 = ResolutionAdapter.plan(1440, 1080, 960, 540);
        Mini.isTrue(g3.letterbox(), "4:3 pillarboxed");
        Mini.eq(540, g3.dstY1() - g3.dstY0(), "pillar height full");
        Mini.lt(g3.dstX1() - g3.dstX0(), 960, "pillar narrower than output");
        Mini.near(720.0d, g3.dstX1() - g3.dstX0(), 4.0d, "aspect-fit width ~720");

        // 0x0 minimized window
        Mini.isTrue(!ResolutionAdapter.isCapturable(0, 0), "0x0 not capturable");
        Mini.isTrue(!ResolutionAdapter.isCapturable(0, 1080), "0xH not capturable");
        Mini.isTrue(!ResolutionAdapter.isCapturable(1920, 0), "Wx0 not capturable");

        // HiDPI 2x: physical pixels flow through
        var hidpi = ResolutionAdapter.plan(3840, 2160, 1920, 1080);
        Mini.isTrue(hidpi.isValid(), "HiDPI 2x geometry valid");
        Mini.isTrue(!hidpi.letterbox(), "HiDPI same aspect no letterbox");

        // degenerate tiny sizes still valid
        var tiny = ResolutionAdapter.plan(320, 200, 2, 2);
        Mini.isTrue(tiny.isValid(), "tiny sizes never crash");
    }
}
