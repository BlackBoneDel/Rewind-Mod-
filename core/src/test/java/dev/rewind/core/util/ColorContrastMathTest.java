package dev.rewind.core.util;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** TC-F4-M4-02: WCAG AA >= 4.5:1 for every shipped palette role. */
public final class ColorContrastMathTest implements Case {
    @Override
    public void run() {
        Mini.eq(1.0d, ColorContrastMath.contrastRatio(0x000000, 0x000000), "same color = 1:1");
        Mini.eq(21.0d, ColorContrastMath.contrastRatio(0xFFFFFF, 0x000000), "white/black = 21:1");
        Mini.near(4.5d, ColorContrastMath.contrastRatio(0x767676, 0xFFFFFF), 0.1d,
                "gray 118 on white ~= 4.5:1 (WCAG sample)");
        Mini.isTrue(ColorContrastMath.meetsAa(0xFFFFFF, 0x000000), "white on black AA");
        Mini.isTrue(!ColorContrastMath.meetsAa(0x777777, 0x888888), "low contrast fails");

        Mini.eq(0, ColorContrastMath.auditPalettes().size(),
                "all built-in palettes pass AA: " + ColorContrastMath.auditPalettes());
        Mini.isTrue(ColorContrastMath.builtInPalettes().containsKey("HIGH_CONTRAST"),
                "HIGH_CONTRAST shipped");
        Mini.isTrue(ColorContrastMath.builtInPalettes().containsKey("DEUTERANOPIA"),
                "colorblind palettes shipped");
        Mini.near(1.0d, 0.2126d + 0.7152d + 0.0722d, 0.0001d, "luminance weights sum 1");
        Mini.isTrue(ColorContrastMath.luminance(0xFFFFFF) > 0.99d, "white luminance ~1");
        Mini.isTrue(ColorContrastMath.luminance(0x000000) < 0.01d, "black luminance ~0");
    }
}
