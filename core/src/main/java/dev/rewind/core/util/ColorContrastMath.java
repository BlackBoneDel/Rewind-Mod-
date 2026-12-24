package dev.rewind.core.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * WCAG 2.1 contrast math (Q80, TC-F4-M4-02): every editor theme and
 * colorblind palette must keep text/UI contrast >= 4.5:1 (WCAG AA).
 */
public final class ColorContrastMath {

    private ColorContrastMath() {
    }

    /** Relative luminance per WCAG (sRGB, gamma-expanded). */
    public static double luminance(int rgb) {
        double[] c = {((rgb >> 16) & 0xFF) / 255.0d,
                ((rgb >> 8) & 0xFF) / 255.0d,
                (rgb & 0xFF) / 255.0d};
        double[] lin = new double[3];
        for (int i = 0; i < 3; i++) {
            lin[i] = c[i] <= 0.04045d ? c[i] / 12.92d
                    : Math.pow((c[i] + 0.055d) / 1.055d, 2.4d);
        }
        return 0.2126d * lin[0] + 0.7152d * lin[1] + 0.0722d * lin[2];
    }

    /** Contrast ratio in [1, 21]. */
    public static double contrastRatio(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        double lighter = Math.max(la, lb);
        double darker = Math.min(la, lb);
        return (lighter + 0.05d) / (darker + 0.05d);
    }

    public static boolean meetsAa(int foreground, int background) {
        return contrastRatio(foreground, background) >= 4.5d;
    }

    /** theme -> (role -> rgb) palettes shipped with the editor. */
    public static Map<String, Map<String, Integer>> builtInPalettes() {
        Map<String, Map<String, Integer>> palettes = new LinkedHashMap<>();
        Map<String, Integer> dark = new LinkedHashMap<>();
        dark.put("text", 0xE6E6E6);
        dark.put("background", 0x1E1E1E);
        dark.put("accent", 0x4FC1FF);
        palettes.put("DARK_MODERN", dark);
        Map<String, Integer> hc = new LinkedHashMap<>();
        hc.put("text", 0xFFFFFF);
        hc.put("background", 0x000000);
        hc.put("accent", 0xFFD700);
        palettes.put("HIGH_CONTRAST", hc);
        // colorblind-safe: sky/amber/white on near-black (hue-independent contrast)
        Map<String, Integer> deuter = new LinkedHashMap<>();
        deuter.put("text", 0xFFFFFF);
        deuter.put("background", 0x101010);
        deuter.put("accent", 0xFFB000);
        palettes.put("DEUTERANOPIA", deuter);
        palettes.put("PROTANOPIA", new LinkedHashMap<>(deuter));
        palettes.put("TRITANOPIA", new LinkedHashMap<>(deuter));
        return palettes;
    }

    /** Every text/accent role of every palette must meet AA on its background. */
    public static List<String> auditPalettes() {
        List<String> failures = new java.util.ArrayList<>();
        for (var entry : builtInPalettes().entrySet()) {
            Map<String, Integer> roles = entry.getValue();
            int bg = roles.get("background");
            for (var role : roles.entrySet()) {
                if (role.getKey().equals("background")) {
                    continue;
                }
                if (!meetsAa(role.getValue(), bg)) {
                    failures.add(entry.getKey() + "/" + role.getKey());
                }
            }
        }
        return failures;
    }
}
